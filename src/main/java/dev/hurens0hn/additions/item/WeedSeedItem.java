package dev.hurens0hn.additions.item;

import dev.hurens0hn.additions.block.WeedCropBlockEntity;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.registry.ModBlocks;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.ItemStackUtil;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.List;

/**
 * Strain-tagged cannabis seed item. Right-clicking the top of farmland plants WeedCropBlock.
 */
public class WeedSeedItem extends AbstractStrainItem {
    public WeedSeedItem(Settings settings) {
        super(settings, AssetPathsRegistry.ITEM_WEED_SEED, Items.WHEAT_SEEDS, "Seeds");
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        BlockPos clickedPos = context.getBlockPos();
        if (context.getSide() != Direction.UP || !world.getBlockState(clickedPos).isOf(Blocks.FARMLAND)) {
            return ActionResult.PASS;
        }

        BlockPos plantPos = clickedPos.up();
        if (!world.getBlockState(plantPos).isReplaceable() || !world.getFluidState(plantPos).isEmpty()) {
            return ActionResult.PASS;
        }

        if (world.isClient()) {
            return ActionResult.SUCCESS;
        }

        ItemStack stack = context.getStack();
        StrainDataComponent data = ItemStackUtil.getStrainData(stack);

        world.setBlockState(plantPos, ModBlocks.WEED_CROP.getDefaultState());
        if (world.getBlockEntity(plantPos) instanceof WeedCropBlockEntity be) {
            be.setStrainData(data);
        }
        world.playSound(null, plantPos, SoundEvents.ITEM_CROP_PLANT, SoundCategory.BLOCKS, 1.0f, 1.0f);

        PlayerEntity player = context.getPlayer();
        if (player == null || !player.isCreative()) {
            stack.decrement(1);
        }
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    protected void appendExtraTooltip(List<Text> tooltip, ItemStack stack, StrainDefinition strain, StrainDataComponent data) {
        tooltip.add(Text.literal("Plant on farmland in bright light.").formatted(Formatting.DARK_GREEN));
    }
}
