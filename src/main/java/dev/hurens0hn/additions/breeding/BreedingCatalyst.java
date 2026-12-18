package dev.hurens0hn.additions.breeding;

import dev.hurens0hn.additions.registry.ModItems;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Optional catalysts used in the Breeding Table to bias traits and mutation chances.
 */
public enum BreedingCatalyst {
    NONE(null, "None", 0.0, 0.0f, 0.0f, 0.0f, "Standard crossbreeding"),
    GLOWSTONE_DUST(() -> Items.GLOWSTONE_DUST, "Glowstone Dust", 0.15, 0.08f, 0.0f, 0.0f, "+15% mutation, +8% potency trait"),
    AMETHYST_SHARD(() -> Items.AMETHYST_SHARD, "Amethyst Shard", 0.25, 0.05f, 0.05f, 0.05f, "+25% mutation, +5% all traits"),
    BONE_MEAL(() -> Items.BONE_MEAL, "Bone Meal", 0.05, 0.0f, 0.10f, 0.10f, "+10% yield & growth traits"),
    EMERALD(() -> Items.EMERALD, "Emerald", 0.10, 0.03f, 0.12f, 0.0f, "+10% mutation, +12% yield trait"),
    ENDER_PEARL(() -> Items.ENDER_PEARL, "Ender Pearl", 0.30, 0.10f, 0.0f, 0.0f, "+30% mutation, cosmic secret catalyst"),
    BRUZZLER(() -> ModItems.BRUZZLER, "Bruzzler", 0.20, 0.10f, 0.10f, 0.0f, "+20% mutation, +10% potency & yield, grill secret catalyst"),
    TELEFONANSCHLUSS(() -> ModItems.TELEFONANSCHLUSS, "1&1 Telefonanschluss", 0.25, 0.12f, 0.0f, 0.12f, "+25% mutation, +12% potency & growth, DSL secret catalyst"),
    KUNDENAKQUISE(() -> ModItems.KUNDENAKQUISE, "1&1 Kundenakquise", 0.30, 0.15f, 0.05f, 0.10f, "+30% mutation, +15% potency, DSL secret catalyst");

    private final @Nullable Supplier<Item> itemSupplier;
    private final String label;
    private final double mutationBonus;
    private final float potencyBonus;
    private final float yieldBonus;
    private final float growthBonus;
    private final String description;

    BreedingCatalyst(
            @Nullable Supplier<Item> itemSupplier,
            String label,
            double mutationBonus,
            float potencyBonus,
            float yieldBonus,
            float growthBonus,
            String description
    ) {
        this.itemSupplier = itemSupplier;
        this.label = label;
        this.mutationBonus = mutationBonus;
        this.potencyBonus = potencyBonus;
        this.yieldBonus = yieldBonus;
        this.growthBonus = growthBonus;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public double mutationBonus() {
        return mutationBonus;
    }

    public float potencyBonus() {
        return potencyBonus;
    }

    public float yieldBonus() {
        return yieldBonus;
    }

    public float growthBonus() {
        return growthBonus;
    }

    public String description() {
        return description;
    }

    public static BreedingCatalyst fromStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return NONE;
        }
        for (BreedingCatalyst c : values()) {
            if (c.itemSupplier != null) {
                Item target = c.itemSupplier.get();
                if (target != null && stack.isOf(target)) {
                    return c;
                }
            }
        }
        return NONE;
    }

    public static boolean isValidCatalyst(ItemStack stack) {
        return fromStack(stack) != NONE;
    }
}
