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
 * Fresh or dried cannabis bud item. Fresh buds hang on a Drying Rack; dried buds grind in a Grinder.
 */
public class WeedBudItem extends AbstractStrainItem {
    private final boolean dried;

    public WeedBudItem(Settings settings, boolean dried) {
        super(
                settings,
                dried ? AssetPathsRegistry.ITEM_DRIED_BUD : AssetPathsRegistry.ITEM_FRESH_BUD,
                dried ? Items.DRIED_KELP : Items.GREEN_DYE,
                dried ? "Dried Bud" : "Fresh Bud"
        );
        this.dried = dried;
    }

    public boolean isDried() {
        return dried;
    }

    @Override
    protected void appendExtraTooltip(List<Text> tooltip, ItemStack stack, StrainDefinition strain, StrainDataComponent data) {
        if (dried) {
            tooltip.add(Text.literal("Ready for the Herb Grinder.").formatted(Formatting.GREEN));
        } else {
            tooltip.add(Text.literal("Hang on a Drying Rack to cure.").formatted(Formatting.YELLOW));
        }
    }
}
