package dev.hurens0hn.additions.block;

import com.mojang.serialization.MapCodec;
import dev.hurens0hn.additions.gui.BreedingTableGui;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.blocks.api.BlockModelType;
import eu.pb4.polymer.blocks.api.PolymerBlockModel;
import eu.pb4.polymer.blocks.api.PolymerBlockResourceUtils;
import eu.pb4.polymer.blocks.api.PolymerTexturedBlock;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import xyz.nucleoid.packettweaker.PacketContext;

/**
 * Full-block PolymerTexturedBlock station opening the Strain Crossbreeding sgui.
 */
public class BreedingTableBlock extends Block implements PolymerTexturedBlock {
    public static final MapCodec<BreedingTableBlock> CODEC = createCodec(BreedingTableBlock::new);
    private static volatile BlockState polymerModelState;

    public BreedingTableBlock(Settings settings) {
        super(settings);
    }

    public static void initPolymerState() {
        getPolymerModelState();
    }

    private static BlockState getPolymerModelState() {
        BlockState cached = polymerModelState;
        if (cached == null) {
            BlockState requested = PolymerBlockResourceUtils.requestBlock(
                    BlockModelType.FULL_BLOCK,
                    PolymerBlockModel.of(AssetPathsRegistry.MODEL_BREEDING_TABLE)
            );
            cached = requested != null ? requested : Blocks.FLETCHING_TABLE.getDefaultState();
            polymerModelState = cached;
        }
        return cached;
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity sp)) {
            return ActionResult.PASS;
        }
        world.playSound(null, pos, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 0.5f, 1.3f);
        new BreedingTableGui(sp).open();
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    public BlockState getPolymerBlockState(BlockState state, PacketContext context) {
        if (PolymerResourcePackUtils.hasMainPack(context)) {
            return getPolymerModelState();
        }
        return Blocks.FLETCHING_TABLE.getDefaultState();
    }

    @Override
    public BlockState getPolymerBreakEventBlockState(BlockState state, PacketContext context) {
        return Blocks.OAK_PLANKS.getDefaultState();
    }
}
