package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.data.BowlDataComponent;
import dev.hurens0hn.additions.data.PlayerJournalState;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.effect.StrainEffectManager;
import dev.hurens0hn.additions.effect.ToleranceManager;
import dev.hurens0hn.additions.registry.ModComponents;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.ItemStackUtil;
import dev.hurens0hn.additions.util.StrainTextUtil;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.List;
import java.util.Locale;

/**
 * Reusable smoking piece (Pipe or Bong) backed by BowlDataComponent.
 * Never calls super.finishUsing() so ConsumableComponent does not destroy the reusable item.
 */
public abstract class SmokingPieceItem extends Item implements PolymerItem {
    private final String baseName;
    private final int maxCharges;
    private final float potencyBoost;
    private final boolean waterBong;
    private final Identifier emptyModelId;
    private final Identifier packedModelId;
    private final Item vanillaFallback;
    private final ConsumableComponent consumableTemplate;

    protected SmokingPieceItem(
            Settings settings,
            String baseName,
            int maxCharges,
            float potencyBoost,
            boolean waterBong,
            Identifier emptyModelId,
            Identifier packedModelId,
            Item vanillaFallback,
            UseAction useAction,
            SoundEvent inhaleSound
    ) {
        super(settings.maxCount(1));
        this.baseName = baseName;
        this.maxCharges = maxCharges;
        this.potencyBoost = potencyBoost;
        this.waterBong = waterBong;
        this.emptyModelId = emptyModelId;
        this.packedModelId = packedModelId;
        this.vanillaFallback = vanillaFallback;
        this.consumableTemplate = ConsumableComponent.builder()
                .consumeSeconds(waterBong ? 2.1f : 1.5f)
                .useAction(useAction)
                .sound(Registries.SOUND_EVENT.getEntry(inhaleSound))
                .consumeParticles(false)
                .build();
    }

    @Override
    public Text getName(ItemStack stack) {
        BowlDataComponent bowl = stack.get(ModComponents.BOWL_DATA);
        if (bowl != null && bowl.charges() > 0) {
            StrainDefinition strain = StrainManager.get(bowl.strainId());
            return Text.literal(baseName + " (").styled(s -> s.withItalic(false).withColor(Formatting.WHITE))
                    .append(StrainTextUtil.coloredStrainName(strain))
                    .append(Text.literal(" " + bowl.charges() + "/" + maxCharges + ")").styled(s -> s.withItalic(false).withColor(Formatting.GRAY)));
        }
        return Text.literal(baseName + " (Empty)").styled(s -> s.withItalic(false).withColor(Formatting.GRAY));
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (world.isClient() || !(user instanceof ServerPlayerEntity player)) {
            return ActionResult.PASS;
        }
        ItemStack pieceStack = player.getStackInHand(hand);
        BowlDataComponent bowl = pieceStack.get(ModComponents.BOWL_DATA);

        // Pack bowl when empty (or partially empty if offhand has ground weed)
        Hand otherHand = hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
        ItemStack offStack = player.getStackInHand(otherHand);
        if ((bowl == null || bowl.charges() <= 0) || (bowl.charges() < maxCharges && offStack.isOf(ModItems.GROUND_WEED))) {
            if (offStack.isOf(ModItems.GROUND_WEED)) {
                StrainDataComponent weedData = ItemStackUtil.getStrainData(offStack);
                StrainDefinition strain = StrainManager.get(weedData.strainId());
                if (!player.isCreative()) {
                    offStack.decrement(1);
                }
                pieceStack.set(ModComponents.BOWL_DATA, new BowlDataComponent(strain.id, maxCharges, weedData.potencyTrait()));
                pieceStack.set(DataComponentTypes.CONSUMABLE, consumableTemplate);
                player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_COMPOSTER_FILL_SUCCESS, SoundCategory.PLAYERS, 0.75f, 1.1f);
                player.sendMessage(
                        Text.literal("Packed ").formatted(Formatting.GRAY)
                                .append(StrainTextUtil.coloredStrainName(strain))
                                .append(Text.literal(" (" + maxCharges + "/" + maxCharges + " hits)").formatted(Formatting.GREEN)),
                        true
                );
                return ActionResult.SUCCESS_SERVER;
            }
            if (bowl == null || bowl.charges() <= 0) {
                player.sendMessage(Text.literal("Empty bowl! Hold Ground Herb in your offhand and right-click to pack.").formatted(Formatting.YELLOW), true);
                return ActionResult.FAIL;
            }
        }

        MinecraftServer server = player.getEntityWorld().getServer();
        long now = server != null ? server.getTicks() : 0L;
        long remaining = ToleranceManager.getRemainingCooldownTicks(player.getUuid(), now);
        if (remaining > 0) {
            player.sendMessage(
                    Text.literal("Wait " + String.format(Locale.ROOT, "%.1fs", remaining / 20.0) + " before taking another hit.")
                            .formatted(Formatting.GRAY),
                    true
            );
            return ActionResult.FAIL;
        }

        if (!pieceStack.contains(DataComponentTypes.CONSUMABLE)) {
            pieceStack.set(DataComponentTypes.CONSUMABLE, consumableTemplate);
        }
        return super.use(world, user, hand);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (!world.isClient() && user instanceof ServerPlayerEntity player) {
            BowlDataComponent bowl = stack.get(ModComponents.BOWL_DATA);
            if (bowl != null && bowl.charges() > 0) {
                StrainDefinition strain = StrainManager.get(bowl.strainId());
                if (StrainEffectManager.tryApplySmoke(player, strain, bowl.potencyTrait(), potencyBoost, waterBong)) {
                    PlayerJournalState.discover(player, strain.id);
                    player.incrementStat(Stats.USED.getOrCreateStat(this));
                    BowlDataComponent next = bowl.consumeCharge();
                    if (next.charges() <= 0) {
                        stack.remove(ModComponents.BOWL_DATA);
                        stack.remove(DataComponentTypes.CONSUMABLE);
                        player.sendMessage(Text.literal("Bowl cashed! Hold Ground Herb in offhand to repack.").formatted(Formatting.GRAY), true);
                    } else {
                        stack.set(ModComponents.BOWL_DATA, next);
                    }
                }
            } else {
                stack.remove(ModComponents.BOWL_DATA);
                stack.remove(DataComponentTypes.CONSUMABLE);
            }
        }
        // Intentionally do NOT call super.finishUsing so the reusable piece is never deleted.
        return stack;
    }

    @Override
    public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
        return vanillaFallback;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        if (!PolymerResourcePackUtils.hasMainPack(context)) {
            return null;
        }
        BowlDataComponent bowl = stack.get(ModComponents.BOWL_DATA);
        return (bowl != null && bowl.charges() > 0) ? packedModelId : emptyModelId;
    }

    @Override
    public void modifyClientTooltip(List<Text> tooltip, ItemStack stack, PacketContext context) {
        BowlDataComponent bowl = stack.get(ModComponents.BOWL_DATA);
        if (bowl != null && bowl.charges() > 0) {
            StrainDefinition strain = StrainManager.get(bowl.strainId());
            tooltip.add(Text.literal("Loaded: ").formatted(Formatting.GRAY).append(StrainTextUtil.coloredStrainName(strain)));
            tooltip.add(Text.literal("Hits left: " + bowl.charges() + "/" + maxCharges).formatted(Formatting.AQUA));
        } else {
            tooltip.add(Text.literal("Empty - hold Ground Herb in offhand & right-click to pack.").formatted(Formatting.GRAY));
        }
        if (potencyBoost > 1.01f) {
            tooltip.add(Text.literal(String.format(Locale.ROOT, "Water filtration: +%.0f%% potency & duration", (potencyBoost - 1.0f) * 100f))
                    .formatted(Formatting.BLUE));
        }
    }
}
