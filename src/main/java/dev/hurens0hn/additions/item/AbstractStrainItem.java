package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.util.ItemStackUtil;
import dev.hurens0hn.additions.util.StrainTextUtil;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.List;

/**
 * Shared PolymerItem base for all strain-tagged hurens0hn-additions items (seeds, buds, ground herb, joints).
 */
public abstract class AbstractStrainItem extends Item implements PolymerItem {
    private final Identifier modelId;
    private final Item vanillaFallback;
    private final String suffix;

    protected AbstractStrainItem(Settings settings, Identifier modelId, Item vanillaFallback, String suffix) {
        super(settings);
        this.modelId = modelId;
        this.vanillaFallback = vanillaFallback;
        this.suffix = suffix;
    }

    @Override
    public Text getName(ItemStack stack) {
        StrainDataComponent data = ItemStackUtil.getStrainData(stack);
        StrainDefinition strain = StrainManager.get(data.strainId());
        return StrainTextUtil.prefixedItemName(strain, suffix);
    }

    @Override
    public Item getPolymerItem(ItemStack itemStack, PacketContext context) {
        return vanillaFallback;
    }

    @Override
    public @Nullable Identifier getPolymerItemModel(ItemStack stack, PacketContext context) {
        return PolymerResourcePackUtils.hasMainPack(context) ? modelId : null;
    }

    @Override
    public void modifyBasePolymerItemStack(ItemStack out, ItemStack stack, PacketContext context) {
        if (PolymerResourcePackUtils.hasMainPack(context)) {
            StrainDataComponent data = ItemStackUtil.getStrainData(stack);
            StrainDefinition strain = StrainManager.get(data.strainId());
            out.set(
                    DataComponentTypes.CUSTOM_MODEL_DATA,
                    new CustomModelDataComponent(List.of(), List.of(), List.of(), List.of(strain.rgbColor()))
            );
        }
    }

    @Override
    public void modifyClientTooltip(List<Text> tooltip, ItemStack stack, PacketContext context) {
        StrainDataComponent data = ItemStackUtil.getStrainData(stack);
        StrainDefinition strain = StrainManager.get(data.strainId());
        StrainTextUtil.appendStrainTooltip(tooltip, strain, data);
        appendExtraTooltip(tooltip, stack, strain, data);
    }

    protected void appendExtraTooltip(List<Text> tooltip, ItemStack stack, StrainDefinition strain, StrainDataComponent data) {
    }
}
