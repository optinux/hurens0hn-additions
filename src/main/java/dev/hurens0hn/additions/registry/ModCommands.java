package dev.hurens0hn.additions.registry;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.hurens0hn.additions.breeding.BreedingManager;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.PlayerJournalState;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.data.StrainTier;
import dev.hurens0hn.additions.effect.StrainEffectManager;
import dev.hurens0hn.additions.effect.ToleranceManager;
import dev.hurens0hn.additions.entity.AtzeProfileHelper;
import dev.hurens0hn.additions.entity.AtzeSchroederEntity;
import dev.hurens0hn.additions.entity.AtzeSpawnerManager;
import dev.hurens0hn.additions.item.AtzeWearableItem;
import dev.hurens0hn.additions.item.BruzzlerItem;
import dev.hurens0hn.additions.util.ItemStackUtil;
import dev.hurens0hn.additions.util.StrainTextUtil;
import eu.pb4.polymer.core.api.item.PolymerItemGroupUtils;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/**
 * Registers operator-only /weed administrative and QoL commands.
 */
public final class ModCommands {
    private static final Map<String, Item> GIVE_ITEMS = new LinkedHashMap<>();
    private static final Set<Item> STRAIN_TAGGED_ITEMS = Set.of(
            ModItems.WEED_SEED,
            ModItems.FRESH_BUD,
            ModItems.DRIED_BUD,
            ModItems.GROUND_WEED,
            ModItems.JOINT
    );

    static {
        GIVE_ITEMS.put("weed_seed", ModItems.WEED_SEED);
        GIVE_ITEMS.put("fresh_bud", ModItems.FRESH_BUD);
        GIVE_ITEMS.put("dried_bud", ModItems.DRIED_BUD);
        GIVE_ITEMS.put("ground_weed", ModItems.GROUND_WEED);
        GIVE_ITEMS.put("joint", ModItems.JOINT);
        GIVE_ITEMS.put("rolling_paper", ModItems.ROLLING_PAPER);
        GIVE_ITEMS.put("grinder", ModItems.GRINDER);
        GIVE_ITEMS.put("pipe", ModItems.PIPE);
        GIVE_ITEMS.put("bong", ModItems.BONG);
        GIVE_ITEMS.put("strain_journal", ModItems.STRAIN_JOURNAL);
        GIVE_ITEMS.put("drying_rack", ModItems.DRYING_RACK);
        GIVE_ITEMS.put("breeding_table", ModItems.BREEDING_TABLE);
        GIVE_ITEMS.put("bruzzler", ModItems.BRUZZLER);
        GIVE_ITEMS.put("atze_red_shirt", ModItems.ATZE_RED_SHIRT);
        GIVE_ITEMS.put("atze_wig", ModItems.ATZE_WIG);
    }

    private static final SuggestionProvider<ServerCommandSource> ITEM_SUGGESTIONS = (ctx, builder) ->
            CommandSource.suggestMatching(GIVE_ITEMS.keySet(), builder);

    private static final SuggestionProvider<ServerCommandSource> STRAIN_SUGGESTIONS = (ctx, builder) ->
            CommandSource.suggestMatching(StrainManager.allIds(), builder);

    private static final SuggestionProvider<ServerCommandSource> UNLOCK_SUGGESTIONS = (ctx, builder) -> {
        List<String> opts = new ArrayList<>(StrainManager.allIds());
        opts.add("all");
        return CommandSource.suggestMatching(opts, builder);
    };

    private ModCommands() {
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("weed")
                    .requires(source -> source.hasPermissionLevel(2))
                    .then(CommandManager.literal("give")
                            .then(CommandManager.argument("player", EntityArgumentType.player())
                                    .then(CommandManager.argument("item", StringArgumentType.word())
                                            .suggests(ITEM_SUGGESTIONS)
                                            .executes(ctx -> executeGive(ctx, null, 1))
                                            .then(CommandManager.argument("strain", StringArgumentType.word())
                                                    .suggests(STRAIN_SUGGESTIONS)
                                                    .executes(ctx -> executeGive(ctx, StringArgumentType.getString(ctx, "strain"), 1))
                                                    .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 64))
                                                            .executes(ctx -> executeGive(
                                                                    ctx,
                                                                    StringArgumentType.getString(ctx, "strain"),
                                                                    IntegerArgumentType.getInteger(ctx, "count")
                                                            )))))))
                    .then(CommandManager.literal("reload")
                            .executes(ModCommands::executeReload))
                    .then(CommandManager.literal("strains")
                            .executes(ModCommands::executeStrains))
                    .then(CommandManager.literal("clear")
                            .executes(ctx -> executeClear(ctx, ctx.getSource().getPlayerOrThrow()))
                            .then(CommandManager.argument("player", EntityArgumentType.player())
                                    .executes(ctx -> executeClear(ctx, EntityArgumentType.getPlayer(ctx, "player")))))
                    .then(CommandManager.literal("unlock")
                            .then(CommandManager.argument("player", EntityArgumentType.player())
                                    .then(CommandManager.argument("target", StringArgumentType.word())
                                            .suggests(UNLOCK_SUGGESTIONS)
                                            .executes(ModCommands::executeUnlock))))
            );

            dispatcher.register(CommandManager.literal("atze")
                    .requires(source -> source.hasPermissionLevel(2))
                    .then(CommandManager.literal("spawn")
                            .executes(ModCommands::executeAtzeSpawn))
                    .then(CommandManager.literal("despawn")
                            .executes(ModCommands::executeAtzeDespawn))
                    .then(CommandManager.literal("reload")
                            .executes(ModCommands::executeAtzeReload))
            );
        });
    }

    private static int executeGive(CommandContext<ServerCommandSource> ctx, String strainArg, int count) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "player");
        String itemKey = StringArgumentType.getString(ctx, "item").toLowerCase(Locale.ROOT);
        Item item = GIVE_ITEMS.get(itemKey);
        if (item == null) {
            ctx.getSource().sendError(Text.literal("Unknown hurens0hn-additions item '" + itemKey + "'."));
            return 0;
        }

        ItemStack stack;
        if (STRAIN_TAGGED_ITEMS.contains(item)) {
            String strainId = strainArg != null ? strainArg : StrainManager.getDefault().id;
            if (strainArg != null && !StrainManager.exists(strainId)) {
                ctx.getSource().sendError(Text.literal("Unknown strain '" + strainArg + "'. Use /weed strains to list valid IDs."));
                return 0;
            }
            stack = ItemStackUtil.createStrainStack(item, strainId, Math.min(count, item.getMaxCount()));
        } else if (item == ModItems.BRUZZLER) {
            stack = BruzzlerItem.createStack(Math.min(count, item.getMaxCount()));
        } else if (item == ModItems.ATZE_RED_SHIRT) {
            stack = AtzeWearableItem.createRedShirtStack();
        } else if (item == ModItems.ATZE_WIG) {
            stack = AtzeWearableItem.createWigStack();
        } else {
            stack = new ItemStack(item, Math.min(count, item.getMaxCount()));
        }

        ItemStack displayCopy = stack.copy();
        target.getInventory().offerOrDrop(stack);
        ctx.getSource().sendFeedback(() -> Text.literal("Gave ")
                .append(Text.literal(displayCopy.getCount() + "x ").formatted(Formatting.GRAY))
                .append(displayCopy.getName())
                .append(Text.literal(" to " + target.getName().getString()).formatted(Formatting.GRAY)), true);
        return 1;
    }

    private static int executeReload(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        MinecraftServer server = source.getServer();

        ConfigManager.load();
        AtzeProfileHelper.invalidate();
        StrainManager.reloadCustomOverrides();
        BreedingManager.reloadCustomOverrides();
        if (server != null) {
            AtzeSpawnerManager.refreshLoadedEntities(server);
        }
        PolymerItemGroupUtils.invalidateItemGroupCache();

        if (server != null) {
            server.reloadResources(server.getDataPackManager().getEnabledIds())
                    .thenRun(() -> server.execute(() -> {
                        PolymerItemGroupUtils.invalidateItemGroupCache();
                        source.sendFeedback(() -> Text.literal(
                                "hurens0hn-additions reloaded (" + StrainManager.all().size() + " strains, "
                                        + BreedingManager.allRules().size() + " breeding rules)."
                        ).formatted(Formatting.GREEN), true);
                    }));
            return 1;
        }

        source.sendFeedback(() -> Text.literal("hurens0hn-additions config reloaded.").formatted(Formatting.GREEN), true);
        return 1;
    }

    private static int executeStrains(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        Collection<StrainDefinition> all = StrainManager.all();
        source.sendFeedback(() -> Text.literal("=== hurens0hn-additions Strains (" + all.size() + ") ===").formatted(Formatting.GOLD, Formatting.BOLD), false);

        for (StrainTier tier : StrainTier.values()) {
            List<StrainDefinition> group = all.stream().filter(s -> s.tierEnum() == tier).toList();
            if (group.isEmpty()) {
                continue;
            }
            MutableText line = Text.literal(" ").append(StrainTextUtil.tierBadge(tier)).append(Text.literal(": ").formatted(Formatting.GRAY));
            for (int i = 0; i < group.size(); i++) {
                StrainDefinition s = group.get(i);
                if (i > 0) {
                    line.append(Text.literal(", ").formatted(Formatting.DARK_GRAY));
                }
                line.append(StrainTextUtil.coloredStrainName(s))
                        .append(Text.literal(" (" + s.id + ")").formatted(Formatting.DARK_GRAY));
            }
            source.sendFeedback(() -> line, false);
        }
        return all.size();
    }

    private static int executeClear(CommandContext<ServerCommandSource> ctx, ServerPlayerEntity target) {
        StrainEffectManager.clearPlayer(target);
        ToleranceManager.clear(target.getUuid());
        ctx.getSource().sendFeedback(() -> Text.literal("Cleared hurens0hn-additions effects & tolerance for " + target.getName().getString() + ".").formatted(Formatting.GREEN), true);
        return 1;
    }

    private static int executeUnlock(CommandContext<ServerCommandSource> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "player");
        String arg = StringArgumentType.getString(ctx, "target").toLowerCase(Locale.ROOT);
        if ("all".equals(arg)) {
            int count = PlayerJournalState.unlockAll(target);
            ctx.getSource().sendFeedback(() -> Text.literal("Unlocked " + count + " new strains in " + target.getName().getString() + "'s journal.").formatted(Formatting.GREEN), true);
            return 1;
        }
        if (!StrainManager.exists(arg)) {
            ctx.getSource().sendError(Text.literal("Unknown strain '" + arg + "'."));
            return 0;
        }
        PlayerJournalState.discover(target, arg);
        ctx.getSource().sendFeedback(() -> Text.literal("Unlocked " + arg + " for " + target.getName().getString() + ".").formatted(Formatting.GREEN), true);
        return 1;
    }

    private static int executeAtzeSpawn(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        ServerWorld world = source.getWorld();
        Vec3d pos = source.getPosition();

        AtzeSchroederEntity entity = AtzeSpawnerManager.spawnManual(world, pos, false);
        if (entity == null) {
            source.sendError(Text.literal("Failed to spawn Atze Schröder."));
            return 0;
        }
        source.sendFeedback(() -> Text.translatableWithFallback(
                "command.hurens0hn-additions.atze.spawned",
                "Spawned Atze Schröder at %s.",
                String.format(Locale.ROOT, "%.1f, %.1f, %.1f", pos.x, pos.y, pos.z)
        ).formatted(Formatting.GREEN), true);
        return 1;
    }

    private static int executeAtzeDespawn(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        MinecraftServer server = source.getServer();
        int removed = server != null ? AtzeSpawnerManager.despawnAll(server) : 0;
        source.sendFeedback(
                () -> Text.translatableWithFallback(
                        "command.hurens0hn-additions.atze.despawned",
                        "Despawned %s Atze Schröder NPC(s).",
                        removed
                ).formatted(Formatting.YELLOW),
                true
        );
        return removed;
    }

    private static int executeAtzeReload(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        MinecraftServer server = source.getServer();

        ConfigManager.load();
        AtzeProfileHelper.invalidate();
        PolymerItemGroupUtils.invalidateItemGroupCache();
        if (server != null) {
            AtzeSpawnerManager.refreshLoadedEntities(server);
        }
        source.sendFeedback(
                () -> Text.translatableWithFallback(
                        "command.hurens0hn-additions.atze.reloaded",
                        "Reloaded Atze Schröder config and refreshed active NPCs."
                ).formatted(Formatting.GREEN),
                true
        );
        return 1;
    }
}
