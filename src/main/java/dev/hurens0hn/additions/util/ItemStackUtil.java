package dev.hurens0hn.additions.util;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.registry.ModComponents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Factory helpers for constructing strain-tagged hurens0hn-additions ItemStacks.
 */
public final class ItemStackUtil {
    private ItemStackUtil() {
    }

    public static ItemStack createStrainStack(Item item, String strainId, int count) {
        String normalized = StrainManager.get(strainId).id;
        return createStrainStack(item, StrainDataComponent.of(normalized), count);
    }

    public static ItemStack createStrainStack(Item item, StrainDataComponent data, int count) {
        ItemStack stack = new ItemStack(item, count);
        StrainDataComponent safe = data != null ? data : StrainDataComponent.DEFAULT;
        stack.set(ModComponents.STRAIN_DATA, safe);
        return stack;
    }

    public static StrainDataComponent getStrainData(ItemStack stack) {
        StrainDataComponent data = stack.get(ModComponents.STRAIN_DATA);
        return data != null ? data : StrainDataComponent.of(StrainManager.getDefault().id);
    }

    public static boolean sameStrainData(ItemStack a, ItemStack b) {
        return getStrainData(a).strainId().equals(getStrainData(b).strainId());
    }
}
