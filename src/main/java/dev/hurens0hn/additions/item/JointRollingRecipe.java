package dev.hurens0hn.additions.item;

import com.mojang.serialization.MapCodec;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.registry.ModRecipes;
import dev.hurens0hn.additions.util.ItemStackUtil;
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
 * Shapeless special crafting recipe: 1x Rolling Paper + 1x Ground Herb -> 1x Strain Joint,
 * preserving StrainDataComponent and traits across standard crafting grids.
 */
public class JointRollingRecipe extends SpecialCraftingRecipe {
    public JointRollingRecipe(CraftingRecipeCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingRecipeInput input, World world) {
        boolean foundPaper = false;
        boolean foundWeed = false;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.isOf(ModItems.ROLLING_PAPER) && !foundPaper) {
                foundPaper = true;
            } else if (stack.isOf(ModItems.GROUND_WEED) && !foundWeed) {
                foundWeed = true;
            } else {
                return false;
            }
        }
        return foundPaper && foundWeed;
    }

    @Override
    public ItemStack craft(CraftingRecipeInput input, RegistryWrapper.WrapperLookup registries) {
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getStackInSlot(i);
            if (stack.isOf(ModItems.GROUND_WEED)) {
                StrainDataComponent data = ItemStackUtil.getStrainData(stack);
                return ItemStackUtil.createStrainStack(ModItems.JOINT, data, 1);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public RecipeSerializer<? extends SpecialCraftingRecipe> getSerializer() {
        return ModRecipes.JOINT_ROLLING;
    }

    public static final class Serializer implements RecipeSerializer<JointRollingRecipe>, PolymerObject {
        private final SpecialCraftingRecipe.SpecialRecipeSerializer<JointRollingRecipe> delegate =
                new SpecialCraftingRecipe.SpecialRecipeSerializer<>(JointRollingRecipe::new);

        @Override
        public MapCodec<JointRollingRecipe> codec() {
            return delegate.codec();
        }

        @Override
        public PacketCodec<RegistryByteBuf, JointRollingRecipe> packetCodec() {
            return delegate.packetCodec();
        }
    }
}
