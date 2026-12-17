package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/**
 * Finely ground herb ready to roll into a Joint or pack into a Pipe/Bong.
 */
public class GroundWeedItem extends AbstractStrainItem {
    public GroundWeedItem(Settings settings) {
        super(settings, AssetPathsRegistry.ITEM_GROUND_WEED, Items.SUGAR, "Ground Herb");
    }

    @Override
    protected void appendExtraTooltip(List<Text> tooltip, ItemStack stack, StrainDefinition strain, StrainDataComponent data) {
        tooltip.add(Text.literal("Roll with Rolling Paper or pack a Pipe/Bong.").formatted(Formatting.GREEN));
    }
}
