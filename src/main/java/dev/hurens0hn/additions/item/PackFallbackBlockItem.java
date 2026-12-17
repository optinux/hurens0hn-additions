package dev.hurens0hn.additions.item;

import eu.pb4.polymer.core.api.item.PolymerBlockItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

/**
 * PolymerBlockItem that uses the custom item model when the server resource pack is active
 * and falls back cleanly to the vanilla item model when packless.
 */
public class PackFallbackBlockItem extends PolymerBlockItem {
    public PackFallbackBlockItem(Block block, Settings settings, Item vanillaFallback) {
        super(block, settings, vanillaFallback, true);
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? super.getPolymerItemModel(stack, context) : null;
    }
}
