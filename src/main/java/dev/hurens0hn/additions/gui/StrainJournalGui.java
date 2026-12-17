package dev.hurens0hn.additions.gui;

import dev.hurens0hn.additions.breeding.BreedingManager;
import dev.hurens0hn.additions.breeding.BreedingRule;
import dev.hurens0hn.additions.data.PlayerJournalState;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainEffectEntry;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.data.StrainTier;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.ItemStackUtil;
import dev.hurens0hn.additions.util.StrainTextUtil;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Paginated 9x6 sgui Strain Journal displaying discovered strains, tiers, effects, and breeding hints.
 */
public class StrainJournalGui extends SimpleGui {
    private static final int[] CONTENT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private @Nullable StrainTier filterTier = null;
    private int page = 0;

    public StrainJournalGui(ServerPlayerEntity player) {
        super(ScreenHandlerType.GENERIC_9X6, player, false);
        this.setTitle(Text.literal("Strain Journal").formatted(Formatting.DARK_GREEN, Formatting.BOLD));
        render();
    }

    private void render() {
        GuiSlotHelper.fillBackground(this, Items.BLACK_STAINED_GLASS_PANE);

        Set<String> discovered = PlayerJournalState.get(player.getEntityWorld().getServer())
                .getDiscovered(player.getUuid());

        // Top row filter buttons
        renderFilterButton(2, null, "All Tiers", Items.NETHER_STAR);
        renderFilterButton(3, StrainTier.COMMON, "Common", Items.LIME_DYE);
        renderFilterButton(4, StrainTier.UNCOMMON, "Uncommon", Items.LIGHT_BLUE_DYE);
        renderFilterButton(5, StrainTier.RARE, "Rare", Items.MAGENTA_DYE);
        renderFilterButton(6, StrainTier.LEGENDARY, "Legendary", Items.ORANGE_DYE);

        List<StrainDefinition> list = new ArrayList<>();
        for (StrainDefinition def : StrainManager.all()) {
            if (filterTier == null || def.tierEnum() == filterTier) {
                list.add(def);
            }
        }

        int totalPages = Math.max(1, (int) Math.ceil(list.size() / (double) CONTENT_SLOTS.length));
        this.page = Math.max(0, Math.min(totalPages - 1, this.page));

        int start = this.page * CONTENT_SLOTS.length;
        for (int i = 0; i < CONTENT_SLOTS.length; i++) {
            int slot = CONTENT_SLOTS[i];
            int idx = start + i;
            if (idx >= list.size()) {
                this.setSlot(slot, new GuiElementBuilder(Items.GRAY_STAINED_GLASS_PANE).setName(Text.empty()).hideTooltip());
                continue;
            }
            StrainDefinition strain = list.get(idx);
            boolean unlocked = discovered.contains(strain.id);
            this.setSlot(slot, buildStrainCard(strain, unlocked));
        }

        // Bottom row: Prev, Summary, Next
        if (this.page > 0) {
            this.setSlot(48, new GuiElementBuilder(Items.ARROW)
                    .setName(Text.literal("Previous Page").formatted(Formatting.YELLOW))
                    .setCallback((i, t, a, g) -> {
                        this.page--;
                        render();
                    }));
        }

        int totalStrains = StrainManager.all().size();
        this.setSlot(49, new GuiElementBuilder(Items.BOOK)
                .setName(Text.literal("Journal Progress").formatted(Formatting.GOLD, Formatting.BOLD))
                .addLoreLine(Text.literal("Discovered: " + discovered.size() + " / " + totalStrains).formatted(Formatting.GREEN))
                .addLoreLine(Text.literal("Page " + (this.page + 1) + " / " + totalPages).formatted(Formatting.GRAY)));

        if (this.page < totalPages - 1) {
            this.setSlot(50, new GuiElementBuilder(Items.ARROW)
                    .setName(Text.literal("Next Page").formatted(Formatting.YELLOW))
                    .setCallback((i, t, a, g) -> {
                        this.page++;
                        render();
                    }));
        }
    }

    private void renderFilterButton(int slot, @Nullable StrainTier tier, String label, Item icon) {
        boolean selected = this.filterTier == tier;
        GuiElementBuilder btn = new GuiElementBuilder(icon)
                .setName(Text.literal((selected ? "> " : "") + label).formatted(selected ? Formatting.GOLD : Formatting.GRAY));
        if (selected) {
            btn.glow();
        }
        btn.setCallback((i, t, a, g) -> {
            this.filterTier = tier;
            this.page = 0;
            render();
        });
        this.setSlot(slot, btn);
    }

    private GuiElementBuilder buildStrainCard(StrainDefinition strain, boolean unlocked) {
        if (!unlocked) {
            Optional<BreedingRule> ruleOpt = BreedingManager.findHintRuleForResult(strain.id);
            boolean secret = ruleOpt.map(r -> r.secret).orElse(strain.tierEnum() == StrainTier.LEGENDARY);
            GuiElementBuilder locked = new GuiElementBuilder(secret ? Items.AMETHYST_CLUSTER : Items.GRAY_DYE)
                    .setName(Text.literal(secret ? "Secret Strain - ???" : "Undiscovered Strain")
                            .formatted(secret ? Formatting.GOLD : Formatting.DARK_GRAY))
                    .addLoreLine(Text.literal("Tier: ").formatted(Formatting.GRAY).append(StrainTextUtil.tierBadge(strain.tierEnum())));

            if (ruleOpt.isPresent() && !ruleOpt.get().hint.isBlank()) {
                locked.addLoreLine(Text.literal("Hint: " + ruleOpt.get().hint).formatted(Formatting.YELLOW, Formatting.ITALIC));
            } else if (strain.wildDropWeight > 0) {
                locked.addLoreLine(Text.literal("Hint: Found in tall grass or Wandering Traders.").formatted(Formatting.GREEN));
            } else {
                locked.addLoreLine(Text.literal("Hint: Experiment at the Breeding Table!").formatted(Formatting.AQUA));
            }
            return locked;
        }

        ItemStack iconStack = ItemStackUtil.createStrainStack(ModItems.DRIED_BUD, strain.id, 1);
        GuiElementBuilder card = GuiElementBuilder.from(iconStack)
                .setName(StrainTextUtil.coloredStrainName(strain))
                .addLoreLine(Text.literal("Tier: ").formatted(Formatting.GRAY).append(StrainTextUtil.tierBadge(strain.tierEnum())));

        if (!strain.flavorText.isBlank()) {
            card.addLoreLine(Text.literal(strain.flavorText).formatted(Formatting.GRAY, Formatting.ITALIC));
        }

        card.addLoreLine(Text.literal("Base Yield: " + strain.baseYield + " | Grow Time: " + (strain.growthTicks / 20) + "s")
                .formatted(Formatting.DARK_AQUA));

        if (!strain.effects.isEmpty()) {
            card.addLoreLine(Text.literal("Effects:").formatted(Formatting.GREEN));
            for (StrainEffectEntry e : strain.effects) {
                card.addLoreLine(Text.literal(" - " + summarizeEffect(e)).formatted(Formatting.GRAY));
            }
        }
        return card;
    }

    private static String summarizeEffect(StrainEffectEntry e) {
        return switch (e.normalizedKind()) {
            case "mob_effect" -> stripMc(e.effect) + " Lv." + (e.amplifier + 1) + " (" + (e.safeDurationTicks() / 20) + "s)";
            case "attribute" -> stripMc(e.attribute) + " " + (e.value >= 0 ? "+" : "") + e.value;
            case "behavior" -> e.behavior.replace('_', ' ');
            default -> e.kind;
        };
    }

    private static String stripMc(String id) {
        if (id == null) {
            return "";
        }
        int colon = id.indexOf(':');
        return (colon >= 0 ? id.substring(colon + 1) : id).replace('_', ' ');
    }
}
