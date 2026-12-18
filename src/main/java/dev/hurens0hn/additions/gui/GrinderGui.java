package dev.hurens0hn.additions.gui;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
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

/**
 * sgui menu for grinding Dried Buds into Ground Herb (1 -> 2) and rolling Joints.
 */
public class GrinderGui extends SimpleGui {
    private static final int SLOT_GRIND_IN = 0;
    private static final int SLOT_GRIND_OUT = 1;
    private static final int SLOT_ROLL_PAPER = 2;
    private static final int SLOT_ROLL_WEED = 3;

    private final SimpleInventory inv = new SimpleInventory(4);

    public GrinderGui(ServerPlayerEntity player) {
        super(ScreenHandlerType.GENERIC_9X3, player, false);
        this.setTitle(Text.literal("Herb Grinder & Rolling Tray").formatted(Formatting.DARK_GREEN));
        this.inv.addListener(ignored -> refreshButtons());
        setupLayout();
    }

    private void setupLayout() {
        GuiSlotHelper.fillBackground(this, Items.GRAY_STAINED_GLASS_PANE);

        // Center divider column
        this.setSlot(4, GuiSlotHelper.dividerPane());
        this.setSlot(13, GuiSlotHelper.dividerPane());
        this.setSlot(22, GuiSlotHelper.dividerPane());

        // Labels above stations
        this.setSlot(1, new GuiElementBuilder(Items.GREEN_STAINED_GLASS_PANE)
                .setName(Text.literal("Grind Station").formatted(Formatting.GREEN))
                .addLoreLine(Text.literal("1x Dried Bud -> 2x Ground Herb").formatted(Formatting.GRAY)));

        this.setSlot(6, new GuiElementBuilder(Items.LIME_STAINED_GLASS_PANE)
                .setName(Text.literal("Rolling Station").formatted(Formatting.AQUA))
                .addLoreLine(Text.literal("Rolling Paper + Ground Herb -> Joint").formatted(Formatting.GRAY)));

        // Redirected inventory slots
        this.setSlotRedirect(10, GuiSlotHelper.filteredSlot(inv, SLOT_GRIND_IN, s -> s.isOf(ModItems.DRIED_BUD)));
        this.setSlotRedirect(12, GuiSlotHelper.outputOnlySlot(inv, SLOT_GRIND_OUT));
        this.setSlotRedirect(14, GuiSlotHelper.filteredSlot(inv, SLOT_ROLL_PAPER, s -> s.isOf(ModItems.ROLLING_PAPER)));
        this.setSlotRedirect(15, GuiSlotHelper.filteredSlot(inv, SLOT_ROLL_WEED, s -> s.isOf(ModItems.GROUND_WEED)));

        // Helper hint panes under inputs
        this.setSlot(19, new GuiElementBuilder(Items.DRIED_KELP)
                .setName(Text.literal("Place Dried Bud Above").formatted(Formatting.YELLOW)));
        this.setSlot(21, new GuiElementBuilder(Items.SUGAR)
                .setName(Text.literal("Ground Herb Output").formatted(Formatting.GREEN)));
        this.setSlot(23, new GuiElementBuilder(Items.PAPER)
                .setName(Text.literal("Place Rolling Paper Above").formatted(Formatting.WHITE)));
        this.setSlot(24, new GuiElementBuilder(Items.SUGAR)
                .setName(Text.literal("Place Ground Herb Above").formatted(Formatting.GREEN)));

        refreshButtons();
    }

    private void refreshButtons() {
        // Grind button at slot 11
        ItemStack budIn = inv.getStack(SLOT_GRIND_IN);
        GuiElementBuilder grindBtn = new GuiElementBuilder(Items.FLINT)
                .setName(Text.literal("Grind Bud").formatted(Formatting.GOLD, Formatting.BOLD));
        if (budIn.isOf(ModItems.DRIED_BUD) && !budIn.isEmpty()) {
            StrainDataComponent data = ItemStackUtil.getStrainData(budIn);
            grindBtn.addLoreLine(Text.literal("Input: ").formatted(Formatting.GRAY)
                    .append(StrainTextUtil.coloredStrainName(StrainManager.get(data.strainId()))));
            grindBtn.addLoreLine(Text.literal("Left-click: Grind 1 | Shift-click: Grind all").formatted(Formatting.YELLOW));
            grindBtn.glow();
        } else {
            grindBtn.addLoreLine(Text.literal("Insert Dried Bud on the left").formatted(Formatting.DARK_GRAY));
        }
        grindBtn.setCallback((index, type, action, gui) -> handleGrind(type.shift));
        this.setSlot(11, grindBtn);

        // Roll button at slot 16
        ItemStack paper = inv.getStack(SLOT_ROLL_PAPER);
        ItemStack weed = inv.getStack(SLOT_ROLL_WEED);
        boolean canRoll = !paper.isEmpty() && paper.isOf(ModItems.ROLLING_PAPER)
                && !weed.isEmpty() && weed.isOf(ModItems.GROUND_WEED);

        GuiElementBuilder rollBtn;
        if (canRoll) {
            StrainDataComponent data = ItemStackUtil.getStrainData(weed);
            var strain = StrainManager.get(data.strainId());
            rollBtn = GuiSlotHelper.strainIconBuilder(player, Items.BAMBOO, AssetPathsRegistry.ITEM_JOINT, strain.rgbColor())
                    .setName(Text.literal("Roll ").formatted(Formatting.GREEN, Formatting.BOLD)
                            .append(StrainTextUtil.coloredStrainName(strain))
                            .append(Text.literal(" Joint").formatted(Formatting.GREEN, Formatting.BOLD)))
                    .addLoreLine(Text.literal("Left-click: Roll 1 | Shift-click: Roll batch").formatted(Formatting.YELLOW))
                    .glow();
        } else {
            rollBtn = new GuiElementBuilder(Items.BAMBOO)
                    .setName(Text.literal("Roll Joint").formatted(Formatting.GRAY))
                    .addLoreLine(Text.literal("Requires Rolling Paper + Ground Herb").formatted(Formatting.DARK_GRAY));
        }
        rollBtn.setCallback((index, type, action, gui) -> handleRoll(type.shift));
        this.setSlot(16, rollBtn);
    }

    private void handleGrind(boolean batch) {
        ItemStack in = inv.getStack(SLOT_GRIND_IN);
        if (in.isEmpty() || !in.isOf(ModItems.DRIED_BUD)) {
            return;
        }
        StrainDataComponent data = ItemStackUtil.getStrainData(in);
        ItemStack existingOut = inv.getStack(SLOT_GRIND_OUT);
        if (!existingOut.isEmpty()) {
            if (!existingOut.isOf(ModItems.GROUND_WEED) || !ItemStackUtil.sameStrainData(existingOut, in)) {
                player.sendMessage(Text.literal("Take out the current Ground Herb first!").formatted(Formatting.RED), true);
                return;
            }
        }

        int currentOutCount = existingOut.isEmpty() ? 0 : existingOut.getCount();
        int maxGrindByOutSpace = (64 - currentOutCount) / 2;
        if (maxGrindByOutSpace <= 0) {
            player.sendMessage(Text.literal("Output slot is full!").formatted(Formatting.RED), true);
            return;
        }

        int toGrind = batch ? Math.min(in.getCount(), maxGrindByOutSpace) : 1;
        in.decrement(toGrind);
        if (in.isEmpty()) {
            inv.setStack(SLOT_GRIND_IN, ItemStack.EMPTY);
        }

        if (existingOut.isEmpty()) {
            inv.setStack(SLOT_GRIND_OUT, ItemStackUtil.createStrainStack(ModItems.GROUND_WEED, data, toGrind * 2));
        } else {
            existingOut.increment(toGrind * 2);
        }
        inv.markDirty();

        player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_GRINDSTONE_USE, SoundCategory.PLAYERS, 0.7f, 1.35f);
        refreshButtons();
    }

    private void handleRoll(boolean batch) {
        ItemStack paper = inv.getStack(SLOT_ROLL_PAPER);
        ItemStack weed = inv.getStack(SLOT_ROLL_WEED);
        if (paper.isEmpty() || !paper.isOf(ModItems.ROLLING_PAPER)
                || weed.isEmpty() || !weed.isOf(ModItems.GROUND_WEED)) {
            return;
        }

        StrainDataComponent data = ItemStackUtil.getStrainData(weed);
        int count = batch ? Math.min(paper.getCount(), weed.getCount()) : 1;
        paper.decrement(count);
        weed.decrement(count);
        if (paper.isEmpty()) {
            inv.setStack(SLOT_ROLL_PAPER, ItemStack.EMPTY);
        }
        if (weed.isEmpty()) {
            inv.setStack(SLOT_ROLL_WEED, ItemStack.EMPTY);
        }
        inv.markDirty();

        int remaining = count;
        while (remaining > 0) {
            int stackSize = Math.min(16, remaining);
            player.getInventory().offerOrDrop(ItemStackUtil.createStrainStack(ModItems.JOINT, data, stackSize));
            remaining -= stackSize;
        }

        player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundCategory.PLAYERS, 0.8f, 1.2f);
        refreshButtons();
    }

    @Override
    public void onClose() {
        GuiSlotHelper.returnInventory(player, inv);
        super.onClose();
    }
}
