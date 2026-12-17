package dev.hurens0hn.additions.item;

import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

/**
 * Internal virtual-display item used inside Polymer ItemDisplayElements.
 * Packless clients receive ItemStack.EMPTY so they only see the vanilla fallback block.
 */
public class CropDisplayItem extends Item implements PolymerItem {
    public CropDisplayItem(Settings settings) {
        super(settings);
    }

    @Override
    public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? Items.STICK : Items.AIR;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? stack.get(DataComponentTypes.ITEM_MODEL) : null;
    }

    @Override
    public ItemStack getPolymerItemStack(ItemStack itemStack, TooltipType tooltipType, PacketContext context) {
        if (!PolymerResourcePackUtils.hasMainPack(context)) {
            return ItemStack.EMPTY;
        }
        return PolymerItem.super.getPolymerItemStack(itemStack, tooltipType, context);
    }
}
