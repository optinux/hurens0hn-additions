package dev.hurens0hn.additions.gui;

import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.Predicate;

/**
 * Shared sgui slot and background utilities so GUIs never duplicate inventory boilerplate.
 */
public final class GuiSlotHelper {
    private GuiSlotHelper() {
    }

    public static void fillBackground(SimpleGui gui, Item paneItem) {
        GuiElementBuilder filler = new GuiElementBuilder(paneItem)
                .setName(Text.empty())
                .hideTooltip();
        for (int i = 0; i < gui.getVirtualSize(); i++) {
            gui.setSlot(i, filler);
        }
    }

    public static void returnInventory(ServerPlayerEntity player, Inventory inventory) {
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty()) {
                player.getInventory().offerOrDrop(stack.copy());
                inventory.setStack(i, ItemStack.EMPTY);
            }
        }
    }

    public static Slot filteredSlot(Inventory inventory, int index, Predicate<ItemStack> filter) {
        return new Slot(inventory, index, 0, 0) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return filter.test(stack);
            }
        };
    }

    public static Slot outputOnlySlot(Inventory inventory, int index) {
        return filteredSlot(inventory, index, stack -> false);
    }

    public static GuiElementBuilder dividerPane() {
        return new GuiElementBuilder(Items.BLACK_STAINED_GLASS_PANE)
                .setName(Text.empty())
                .hideTooltip();
    }

    public static GuiElementBuilder strainIconBuilder(
            ServerPlayerEntity player,
            Item vanillaFallback,
            Identifier customModelId,
            int rgbColor
    ) {
        ItemStack stack = new ItemStack(vanillaFallback);
        if (PolymerResourcePackUtils.hasMainPack(player)) {
            stack.set(DataComponentTypes.ITEM_MODEL, customModelId);
            stack.set(
                    DataComponentTypes.CUSTOM_MODEL_DATA,
                    new CustomModelDataComponent(List.of(), List.of(), List.of(), List.of(rgbColor))
            );
        }
        return GuiElementBuilder.from(stack);
    }
}
