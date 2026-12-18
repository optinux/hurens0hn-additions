package dev.hurens0hn.additions.registry;

import dev.hurens0hn.additions.item.JointRollingRecipe;
import dev.hurens0hn.additions.item.PhoneInfusionRecipe;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

/**
 * Registers custom server-side crafting recipe serializers with PolymerObject tagging.
 */
public final class ModRecipes {
    private ModRecipes() {
    }

    public static final RecipeSerializer<JointRollingRecipe> JOINT_ROLLING = Registry.register(
            Registries.RECIPE_SERIALIZER,
            AssetPathsRegistry.id("joint_rolling"),
            new JointRollingRecipe.Serializer()
    );

    public static final RecipeSerializer<PhoneInfusionRecipe> PHONE_INFUSION = Registry.register(
            Registries.RECIPE_SERIALIZER,
            AssetPathsRegistry.id("phone_infusion"),
            new PhoneInfusionRecipe.Serializer()
    );

    public static void init() {
    }
}
