package dev.hurens0hn.additions.breeding;

import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * Data-driven crossbreeding rule loaded from datapack or config JSON.
 */
public class BreedingRule {
    public String parentA = "";
    public String parentB = "";
    public String result = "";
    public int weight = 100;
    public boolean secret = false;
    public String requiredCatalyst = "";
    public String hint = "";

    public void normalize() {
        parentA = normalizeId(parentA);
        parentB = normalizeId(parentB);
        result = normalizeId(result);
        requiredCatalyst = requiredCatalyst == null ? "" : requiredCatalyst.trim().toLowerCase(Locale.ROOT);
        hint = hint == null ? "" : hint.trim();
        weight = Math.max(1, weight);
    }

    public boolean isValid() {
        return !parentA.isEmpty() && !parentB.isEmpty() && !result.isEmpty();
    }

    public boolean matchesParents(String a, String b) {
        return (parentA.equals(a) && parentB.equals(b)) || (parentA.equals(b) && parentB.equals(a));
    }

    public boolean matchesCatalyst(ItemStack catalyst) {
        if (requiredCatalyst.isEmpty()) {
            return true;
        }
        if (catalyst == null || catalyst.isEmpty()) {
            return false;
        }
        Identifier id = Registries.ITEM.getId(catalyst.getItem());
        return id.toString().equals(requiredCatalyst);
    }

    public boolean requiresCatalyst() {
        return !requiredCatalyst.isEmpty();
    }

    private static String normalizeId(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }
}
