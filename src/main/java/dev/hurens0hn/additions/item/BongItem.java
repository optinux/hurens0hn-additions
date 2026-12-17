package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.sound.SoundEvents;

/**
 * Reusable glass bong holding up to 5 hits with +25% potency & duration and bubble FX.
 */
public class BongItem extends SmokingPieceItem {
    public BongItem(Settings settings) {
        super(
                settings,
                "Glass Bong",
                5,
                1.25f,
                true,
                AssetPathsRegistry.ITEM_BONG,
                AssetPathsRegistry.ITEM_BONG_PACKED,
                Items.GLASS_BOTTLE,
                UseAction.DRINK,
                SoundEvents.BLOCK_WATER_AMBIENT
        );
    }
}
