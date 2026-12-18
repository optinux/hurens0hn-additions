package dev.hurens0hn.additions.gui;

import dev.hurens0hn.additions.breeding.BreedingCatalyst;
import dev.hurens0hn.additions.breeding.BreedingManager;
import dev.hurens0hn.additions.breeding.BreedingRule;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.PlayerJournalState;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.ItemStackUtil;
import dev.hurens0hn.additions.util.StrainTextUtil;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Locale;

/**
 * sgui crossbreeding bench: 2 parent seed slots + optional catalyst -> hybrid seed output.
 */
public class BreedingTableGui extends SimpleGui {
    private static final int INV_PARENT_A = 0;
    private static final int INV_CATALYST = 1;
    private static final int INV_PARENT_B = 2;
    private static final int INV_OUTPUT = 3;

    private final SimpleInventory inv = new SimpleInventory(4);

    public BreedingTableGui(ServerPlayerEntity player) {
        super(ScreenHandlerType.GENERIC_9X3, player, false);
        this.setTitle(Text.literal("Strain Breeding Table").formatted(Formatting.DARK_PURPLE));
        this.inv.addListener(ignored -> refreshBreedButton());
        setupLayout();
    }

    private void setupLayout() {
        GuiSlotHelper.fillBackground(this, Items.PURPLE_STAINED_GLASS_PANE);

        this.setSlot(1, new GuiElementBuilder(Items.LIME_STAINED_GLASS_PANE)
                .setName(Text.literal("Parent Seed A").formatted(Formatting.GREEN)));
        this.setSlot(2, new GuiElementBuilder(Items.AMETHYST_SHARD)
                .setName(Text.literal("Optional Catalyst").formatted(Formatting.LIGHT_PURPLE))
                .addLoreLine(Text.literal("Glowstone, Amethyst, Bone Meal, Emerald,").formatted(Formatting.GRAY))
                .addLoreLine(Text.literal("Ender Pearl, Bruzzler, or 1&1 Hardware").formatted(Formatting.GRAY)));
        this.setSlot(3, new GuiElementBuilder(Items.LIME_STAINED_GLASS_PANE)
                .setName(Text.literal("Parent Seed B").formatted(Formatting.GREEN)));

        this.setSlot(5, new GuiElementBuilder(Items.MAGENTA_STAINED_GLASS_PANE)
                .setName(Text.literal("Crossbreed").formatted(Formatting.GOLD)));
        this.setSlot(7, new GuiElementBuilder(Items.LIGHT_BLUE_STAINED_GLASS_PANE)
                .setName(Text.literal("Hybrid Seed Output").formatted(Formatting.AQUA)));

        this.setSlotRedirect(10, GuiSlotHelper.filteredSlot(inv, INV_PARENT_A, s -> s.isOf(ModItems.WEED_SEED)));
        this.setSlotRedirect(11, GuiSlotHelper.filteredSlot(inv, INV_CATALYST, BreedingCatalyst::isValidCatalyst));
        this.setSlotRedirect(12, GuiSlotHelper.filteredSlot(inv, INV_PARENT_B, s -> s.isOf(ModItems.WEED_SEED)));
        this.setSlotRedirect(16, GuiSlotHelper.outputOnlySlot(inv, INV_OUTPUT));

        this.setSlot(13, GuiSlotHelper.dividerPane());
        this.setSlot(15, GuiSlotHelper.dividerPane());

        refreshBreedButton();
    }

    private void refreshBreedButton() {
        ItemStack stackA = inv.getStack(INV_PARENT_A);
        ItemStack stackCat = inv.getStack(INV_CATALYST);
        ItemStack stackB = inv.getStack(INV_PARENT_B);

        boolean ready = !stackA.isEmpty() && stackA.isOf(ModItems.WEED_SEED)
                && !stackB.isEmpty() && stackB.isOf(ModItems.WEED_SEED);

        GuiElementBuilder btn;
        if (!ready) {
            btn = new GuiElementBuilder(Items.BONE_MEAL)
                    .setName(Text.literal("Crossbreed Seeds").formatted(Formatting.GRAY))
                    .addLoreLine(Text.literal("Place two Herb Seeds in Parent A & B").formatted(Formatting.DARK_GRAY));
        } else {
            StrainDataComponent dataA = ItemStackUtil.getStrainData(stackA);
            StrainDataComponent dataB = ItemStackUtil.getStrainData(stackB);
            StrainDefinition defA = StrainManager.get(dataA.strainId());
            StrainDefinition defB = StrainManager.get(dataB.strainId());
            BreedingCatalyst cat = BreedingCatalyst.fromStack(stackCat);

            List<BreedingRule> matches = BreedingManager.findMatchingRules(defA.id, defB.id, stackCat);
            boolean hasSecret = matches.stream().anyMatch(r -> r.secret);
            double mutPct = Math.min(0.85, ConfigManager.get().breedingMutationChance + cat.mutationBonus()) * 100.0;

            btn = new GuiElementBuilder(hasSecret ? Items.NETHER_STAR : Items.HEART_OF_THE_SEA)
                    .setName(Text.literal("Crossbreed!").formatted(Formatting.GOLD, Formatting.BOLD))
                    .addLoreLine(Text.literal("Parents: ").formatted(Formatting.GRAY)
                            .append(StrainTextUtil.coloredStrainName(defA))
                            .append(Text.literal(" x ").formatted(Formatting.GRAY))
                            .append(StrainTextUtil.coloredStrainName(defB)))
                    .addLoreLine(Text.literal("Catalyst: " + cat.label() + " (" + cat.description() + ")").formatted(Formatting.LIGHT_PURPLE))
                    .addLoreLine(Text.literal(String.format(Locale.ROOT, "Wild Mutation Chance: %.0f%%", mutPct)).formatted(Formatting.AQUA));

            if (hasSecret) {
                btn.addLoreLine(Text.literal("Secret Hybrid Resonance Detected!").formatted(Formatting.GOLD, Formatting.BOLD));
            } else if (!matches.isEmpty()) {
                StrainDefinition previewOut = StrainManager.get(matches.get(0).result);
                btn.addLoreLine(Text.literal("Likely Hybrid: ").formatted(Formatting.GREEN)
                        .append(StrainTextUtil.coloredStrainName(previewOut)));
            } else {
                btn.addLoreLine(Text.literal("No fixed cross - inherits parent or mutates!").formatted(Formatting.YELLOW));
            }
            btn.addLoreLine(Text.literal("Click to crossbreed (produces 1-2 seeds)").formatted(Formatting.WHITE));
            btn.glow();
        }

        btn.setCallback((index, type, action, gui) -> performBreed());
        this.setSlot(14, btn);
    }

    private void performBreed() {
        ItemStack stackA = inv.getStack(INV_PARENT_A);
        ItemStack stackCat = inv.getStack(INV_CATALYST);
        ItemStack stackB = inv.getStack(INV_PARENT_B);
        if (stackA.isEmpty() || !stackA.isOf(ModItems.WEED_SEED)
                || stackB.isEmpty() || !stackB.isOf(ModItems.WEED_SEED)) {
            return;
        }

        ItemStack existingOut = inv.getStack(INV_OUTPUT);
        if (!existingOut.isEmpty()) {
            player.sendMessage(Text.literal("Collect the existing hybrid seed from the output slot first!").formatted(Formatting.YELLOW), true);
            return;
        }

        StrainDataComponent dataA = ItemStackUtil.getStrainData(stackA);
        StrainDataComponent dataB = ItemStackUtil.getStrainData(stackB);
        StrainDataComponent childData = BreedingManager.breed(dataA, dataB, stackCat, player.getEntityWorld().getRandom());

        int seedCount = 1 + (player.getEntityWorld().getRandom().nextFloat() < 0.35f ? 1 : 0);
        ItemStack childStack = ItemStackUtil.createStrainStack(ModItems.WEED_SEED, childData, seedCount);

        stackA.decrement(1);
        stackB.decrement(1);
        if (!stackCat.isEmpty()) {
            stackCat.decrement(1);
        }
        if (stackA.isEmpty()) {
            inv.setStack(INV_PARENT_A, ItemStack.EMPTY);
        }
        if (stackB.isEmpty()) {
            inv.setStack(INV_PARENT_B, ItemStack.EMPTY);
        }
        if (stackCat.isEmpty()) {
            inv.setStack(INV_CATALYST, ItemStack.EMPTY);
        }

        inv.setStack(INV_OUTPUT, childStack);
        inv.markDirty();
        PlayerJournalState.discover(player, childData.strainId());

        player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.9f, 1.2f);
        player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_COMPOSTER_FILL_SUCCESS, SoundCategory.PLAYERS, 0.7f, 1.0f);
        refreshBreedButton();
    }

    @Override
    public void onClose() {
        GuiSlotHelper.returnInventory(player, inv);
        super.onClose();
    }
}
