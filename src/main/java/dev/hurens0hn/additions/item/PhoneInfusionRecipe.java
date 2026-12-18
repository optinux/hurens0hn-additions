package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.registry.ModComponents;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.registry.ModRecipes;
import dev.hurens0hn.additions.util.ItemStackUtil;
import com.mojang.serialization.MapCodec;
import dev.hurens0hn.additions.config.ConfigManager;
import eu.pb4.polymer.core.api.utils.PolymerObject;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialCraftingRecipe;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;

/**
 * Shapeless special crafting recipe: 1x (1&1 Kundenakquise or Deluxe) + 1x Strain Joint ->
 * strain-infused phone preserving ModComponents.STRAIN_DATA so Marcell spawns affected by that strain.
 */
public class PhoneInfusionRecipe extends SpecialCraftingRecipe {
    public PhoneInfusionRecipe(CraftingRecipeCategory category) {
        super(category);
    }

    private static boolean isPhone(ItemStack stack) {
        return stack.isOf(ModItems.KUNDENAKQUISE) || stack.isOf(ModItems.KUNDENAKQUISE_DELUXE);
    }

    @Override
    public boolean matches(CraftingRecipeInput input, World world) {
        if (!ConfigManager.get().integration.enabled) {
            return false;
        }
        boolean foundPhone = false;
        boolean foundJoint = false;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (isPhone(stack) && !foundPhone) {
                foundPhone = true;
            } else if (stack.isOf(ModItems.JOINT) && !foundJoint) {
                foundJoint = true;
            } else {
                return false;
            }
        }
        return foundPhone && foundJoint;
    }

    @Override
    public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup registries) {
        ItemStack phone = ItemStack.EMPTY;
        ItemStack joint = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (isPhone(stack)) {
                phone = stack;
            } else if (stack.isOf(ModItems.JOINT)) {
                joint = stack;
            }
        }
        if (phone.isEmpty() || joint.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = phone.copyWithCount(1);
        StrainDataComponent data = ItemStackUtil.getStrainData(joint);
        result.set(ModComponents.STRAIN_DATA, data);
        return result;
    }

    @Override
    public RecipeSerializer<? extends SpecialCraftingRecipe> getSerializer() {
        return ModRecipes.PHONE_INFUSION;
    }

    public static final class Serializer implements RecipeSerializer<PhoneInfusionRecipe>, PolymerObject {
        private final SpecialCraftingRecipe.SpecialRecipeSerializer<PhoneInfusionRecipe> delegate =
                new SpecialCraftingRecipe.SpecialRecipeSerializer<>(PhoneInfusionRecipe::new);

        @Override
        public MapCodec<PhoneInfusionRecipe> codec() {
            return delegate.codec();
        }

        @Override
        public PacketCodec<RegistryByteBuf, PhoneInfusionRecipe> packetCodec() {
            return delegate.packetCodec();
        }
    }
}
