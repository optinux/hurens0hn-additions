package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.sound.SoundEvents;

/**
 * Reusable wooden pipe holding up to 3 hits per packed bowl.
 */
public class PipeItem extends SmokingPieceItem {
    public PipeItem(Settings settings) {
        super(
                settings,
                "Wooden Pipe",
                3,
                1.0f,
                false,
                AssetPathsRegistry.ITEM_PIPE,
                AssetPathsRegistry.ITEM_PIPE_PACKED,
                Items.STICK,
                UseAction.TOOT_HORN,
                SoundEvents.ENTITY_BREEZE_INHALE
        );
    }
}
