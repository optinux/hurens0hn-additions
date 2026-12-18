package dev.hurens0hn.additions.gui;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.item.KundenakquiseItem;
import dev.hurens0hn.additions.marcell.MarcellSavedData;
import dev.hurens0hn.additions.marcell.MarcellVisit;
import dev.hurens0hn.additions.marcell.MarcellVisitManager;
import dev.hurens0hn.additions.registry.ModComponents;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.PermissionHelper;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Paginated 9x6 sgui customer selector opened by right-clicking "1&1 Kundenakquise".
 * Displays online players as heads, marks opted-out / cooldown / capped players as unselectable,
 * and silently schedules a delayed Marcell D'Avis visit on click.
 */
public class KundenakquiseGui extends SimpleGui {
    private static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private final Hand hand;
    private final boolean deluxe;
    private int page = 0;

    public KundenakquiseGui(ServerPlayerEntity player, Hand hand) {
        this(player, hand, false);
    }

    public KundenakquiseGui(ServerPlayerEntity player, Hand hand, boolean deluxe) {
        super(ScreenHandlerType.GENERIC_9X6, player, false);
        this.hand = hand;
        this.deluxe = deluxe;
        if (deluxe) {
            this.setTitle(Text.translatableWithFallback(
                    "gui.hurens0hn-additions.kundenakquise_deluxe.title",
                    "1&1 Kundenakquise DELUXE — Select Raid Target"
            ).formatted(Formatting.DARK_RED, Formatting.BOLD));
        } else {
            this.setTitle(Text.translatableWithFallback(
                    "gui.hurens0hn-additions.kundenakquise.title",
                    "1&1 Kundenakquise — Select Target"
            ).formatted(Formatting.DARK_BLUE, Formatting.BOLD));
        }
        render();
    }

    private void render() {
        GuiSlotHelper.fillBackground(this, this.deluxe ? Items.RED_STAINED_GLASS_PANE : Items.BLACK_STAINED_GLASS_PANE);

        MinecraftServer server = player.getEntityWorld().getServer();
        if (server == null) {
            return;
        }
        MarcellSavedData data = MarcellSavedData.get(server);
        long now = MarcellSavedData.gameTime(server);
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;

        List<ServerPlayerEntity> online = new ArrayList<>(server.getPlayerManager().getPlayerList());
        online.sort(Comparator.comparing(p -> p.getName().getString().toLowerCase()));

        int totalPages = Math.max(1, (int) Math.ceil(online.size() / (double) CONTENT_SLOTS.length));
        this.page = Math.max(0, Math.min(totalPages - 1, this.page));

        int start = this.page * CONTENT_SLOTS.length;
        for (int i = 0; i < CONTENT_SLOTS.length; i++) {
            int slot = CONTENT_SLOTS[i];
            int idx = start + i;
            if (idx >= online.size()) {
                this.setSlot(slot, new GuiElementBuilder(Items.GRAY_STAINED_GLASS_PANE).setName(Text.empty()).hideTooltip());
                continue;
            }
            ServerPlayerEntity target = online.get(idx);
            this.setSlot(slot, buildPlayerHead(target, data, now, cfg));
        }

        if (this.page > 0) {
            this.setSlot(48, new GuiElementBuilder(Items.ARROW)
                    .setName(Text.translatableWithFallback("gui.hurens0hn-additions.prev_page", "Previous Page").formatted(Formatting.YELLOW))
                    .setCallback((i, t, a, g) -> {
                        this.page--;
                        render();
                    }));
        }

        this.setSlot(49, new GuiElementBuilder(Items.COMPASS)
                .setName(Text.translatableWithFallback(
                        "gui.hurens0hn-additions.kundenakquise.info",
                        "Online Customers (%s)",
                        online.size()
                ).formatted(Formatting.GOLD, Formatting.BOLD))
                .addLoreLine(Text.translatableWithFallback(
                        "gui.hurens0hn-additions.kundenakquise.page",
                        "Page %s / %s",
                        this.page + 1,
                        totalPages
                ).formatted(Formatting.GRAY)));

        if (this.page < totalPages - 1) {
            this.setSlot(50, new GuiElementBuilder(Items.ARROW)
                    .setName(Text.translatableWithFallback("gui.hurens0hn-additions.next_page", "Next Page").formatted(Formatting.YELLOW))
                    .setCallback((i, t, a, g) -> {
                        this.page++;
                        render();
                    }));
        }
    }

    private GuiElementBuilder buildPlayerHead(
            ServerPlayerEntity target,
            MarcellSavedData data,
            long now,
            ModConfig.MarcellConfig cfg
    ) {
        boolean optedOut = data.isOptedOut(target.getUuid())
                || PermissionHelper.checkBypass(target, cfg.safeguards.opsBypassByDefault);
        boolean selfBlocked = !cfg.phone.allowSelfTarget && target.getUuid().equals(player.getUuid());
        long targetCooldown = data.getTargetCooldownRemaining(target.getUuid(), now);
        boolean capped = data.countVisitsForPlayer(target.getUuid()) >= cfg.safeguards.maxVisitsPerPlayer;

        GuiElementBuilder head = new GuiElementBuilder(Items.PLAYER_HEAD)
                .setProfile(target.getGameProfile());

        if (optedOut) {
            head.setName(Text.literal(target.getName().getString()).formatted(Formatting.RED, Formatting.STRIKETHROUGH))
                    .addLoreLine(Text.translatableWithFallback(
                            "gui.hurens0hn-additions.kundenakquise.opted_out",
                            "Opted out — cannot be targeted"
                    ).formatted(Formatting.RED));
            return head;
        }
        if (selfBlocked) {
            head.setName(Text.literal(target.getName().getString()).formatted(Formatting.GRAY))
                    .addLoreLine(Text.translatableWithFallback(
                            "gui.hurens0hn-additions.kundenakquise.no_self",
                            "Self-targeting is disabled"
                    ).formatted(Formatting.RED));
            return head;
        }
        if (targetCooldown > 0) {
            long secs = Math.max(1L, (targetCooldown + 19L) / 20L);
            head.setName(Text.literal(target.getName().getString()).formatted(Formatting.YELLOW))
                    .addLoreLine(Text.translatableWithFallback(
                            "gui.hurens0hn-additions.kundenakquise.target_cooldown",
                            "On cooldown (%ss remaining)",
                            secs
                    ).formatted(Formatting.YELLOW));
            return head;
        }
        if (capped) {
            head.setName(Text.literal(target.getName().getString()).formatted(Formatting.YELLOW))
                    .addLoreLine(Text.translatableWithFallback(
                            "gui.hurens0hn-additions.kundenakquise.target_busy",
                            "Already has an active or pending visit"
                    ).formatted(Formatting.YELLOW));
            return head;
        }

        head.setName(Text.literal(target.getName().getString()).formatted(Formatting.AQUA, Formatting.BOLD))
                .addLoreLine(Text.translatableWithFallback(
                        "gui.hurens0hn-additions.kundenakquise.click_dispatch",
                        "Click to dispatch Marcell D'Avis"
                ).formatted(Formatting.GREEN))
                .setCallback((i, t, a, g) -> handleSelect(target.getUuid()));
        return head;
    }

    private void handleSelect(java.util.UUID targetUuid) {
        MinecraftServer server = player.getEntityWorld().getServer();
        if (server == null) {
            return;
        }
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        if (!cfg.enabled) {
            player.closeHandledScreen();
            return;
        }

        ItemStack held = player.getStackInHand(hand);
        boolean validItem = this.deluxe ? held.isOf(ModItems.KUNDENAKQUISE_DELUXE) : held.isOf(ModItems.KUNDENAKQUISE);
        if (!validItem || player.getItemCooldownManager().isCoolingDown(held)) {
            player.closeHandledScreen();
            return;
        }

        ServerPlayerEntity target = server.getPlayerManager().getPlayer(targetUuid);
        MarcellSavedData data = MarcellSavedData.get(server);
        long now = MarcellSavedData.gameTime(server);

        if (target == null
                || data.isOptedOut(targetUuid)
                || PermissionHelper.checkBypass(target, cfg.safeguards.opsBypassByDefault)
                || (!cfg.phone.allowSelfTarget && targetUuid.equals(player.getUuid()))
                || data.getTargetCooldownRemaining(targetUuid, now) > 0
                || data.countVisitsForPlayer(targetUuid) >= cfg.safeguards.maxVisitsPerPlayer) {
            render();
            return;
        }

        if (data.countQueuedVisits() >= cfg.safeguards.maxQueuedVisitsGlobal) {
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.global_cap",
                    "All 1&1 agents are currently booked. Try again shortly."
            ).formatted(Formatting.YELLOW), true);
            player.closeHandledScreen();
            return;
        }

        StrainDataComponent infused = held.get(ModComponents.STRAIN_DATA);
        String infusedId = infused != null ? infused.strainId() : null;
        MarcellVisit queued = MarcellVisitManager.queuePhoneVisit(server, player, target, this.deluxe, infusedId);
        if (queued == null) {
            render();
            return;
        }

        KundenakquiseItem.buildCooldown().set(held, player);
        if (!player.isCreative()) {
            int maxUses = cfg.phone.uses;
            if (maxUses <= 1) {
                held.decrement(1);
            } else {
                int nextDamage = held.getDamage() + 1;
                if (nextDamage >= maxUses) {
                    held.decrement(1);
                } else {
                    held.set(DataComponentTypes.MAX_DAMAGE, maxUses);
                    held.set(DataComponentTypes.DAMAGE, nextDamage);
                }
            }
        }

        player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.UI_BUTTON_CLICK.value(), SoundCategory.PLAYERS, 0.7f, 1.2f);
        if (this.deluxe) {
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.phone_deluxe_dispatched",
                    "DELUXE 1&1 raid squad queued for %s!",
                    target.getName().getString()
            ).formatted(Formatting.RED, Formatting.BOLD), false);
        } else {
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.phone_dispatched",
                    "1&1 appointment queued for %s!",
                    target.getName().getString()
            ).formatted(Formatting.GREEN), false);
        }
        player.closeHandledScreen();
    }
}
