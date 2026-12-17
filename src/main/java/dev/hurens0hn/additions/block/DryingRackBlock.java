package dev.hurens0hn.additions.block;

import com.mojang.serialization.MapCodec;
import dev.hurens0hn.additions.registry.ModBlockEntities;
import dev.hurens0hn.additions.registry.ModItems;
import eu.pb4.polymer.core.api.block.PolymerBlock;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.BlockWithElementHolder;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

/**
 * Multi-slot Drying Rack that converts Fresh Buds into Dried Buds with virtual hanging bud displays.
 */
public class DryingRackBlock extends Block implements PolymerBlock, BlockWithElementHolder, BlockEntityProvider {
    public static final EnumProperty<Direction> FACING = Properties.HORIZONTAL_FACING;
    public static final MapCodec<DryingRackBlock> CODEC = createCodec(DryingRackBlock::new);

    public DryingRackBlock(Settings settings) {
        super(settings);
        this.setDefaultState(this.getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return this.getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.rotate(mirror.getRotation(state.get(FACING)));
    }

    @Override
    protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity sp)) {
            return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
        }
        if (!(world.getBlockEntity(pos) instanceof DryingRackBlockEntity be)) {
            return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
        }

        if (stack.isOf(ModItems.FRESH_BUD)) {
            if (be.tryInsertFreshBud(stack, sp.isCreative())) {
                world.playSound(null, pos, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 0.8f, 1.25f);
                sp.sendMessage(Text.literal("Hung Fresh Bud (" + be.countOccupiedSlots() + "/" + DryingRackBlockEntity.SLOTS + ")").formatted(Formatting.GREEN), true);
                return ActionResult.SUCCESS_SERVER;
            }
            sp.sendMessage(Text.literal("Drying Rack is full!").formatted(Formatting.YELLOW), true);
            return ActionResult.FAIL;
        }
        return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient() || !(player instanceof ServerPlayerEntity sp)) {
            return ActionResult.PASS;
        }
        if (!(world.getBlockEntity(pos) instanceof DryingRackBlockEntity be)) {
            return ActionResult.PASS;
        }

        ItemStack dried = be.tryTakeDriedBud();
        if (!dried.isEmpty()) {
            sp.getInventory().offerOrDrop(dried);
            world.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.8f, 1.15f);
            sp.sendMessage(Text.literal("Collected Dried Bud!").formatted(Formatting.GREEN), true);
            return ActionResult.SUCCESS_SERVER;
        }

        if (sp.isSneaking()) {
            ItemStack any = be.tryTakeAnyBud();
            if (!any.isEmpty()) {
                sp.getInventory().offerOrDrop(any);
                world.playSound(null, pos, SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.BLOCKS, 0.7f, 0.95f);
                return ActionResult.SUCCESS_SERVER;
            }
        }

        if (be.hasAnyDrying()) {
            int pct = be.getHighestProgressPercent();
            sp.sendMessage(Text.literal("Drying (" + be.countOccupiedSlots() + "/" + DryingRackBlockEntity.SLOTS + "): " + pct + "%").formatted(Formatting.GOLD), true);
            return ActionResult.SUCCESS_SERVER;
        }

        sp.sendMessage(Text.literal("Empty Drying Rack - use Fresh Buds to hang them.").formatted(Formatting.GRAY), true);
        return ActionResult.SUCCESS_SERVER;
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new DryingRackBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient() || type != ModBlockEntities.DRYING_RACK) {
            return null;
        }
        return (w, p, s, blockEntity) -> {
            if (blockEntity instanceof DryingRackBlockEntity rack) {
                DryingRackBlockEntity.serverTick(w, p, s, rack);
            }
        };
    }

    @Nullable
    @Override
    public ElementHolder createElementHolder(ServerWorld world, BlockPos pos, BlockState initialBlockState) {
        return new DryingRackElementHolder(initialBlockState);
    }

    @Override
    public boolean tickElementHolder(ServerWorld world, BlockPos pos, BlockState initialBlockState) {
        return false;
    }

    @Override
    public BlockState getPolymerBlockState(BlockState state, PacketContext context) {
        if (PolymerResourcePackUtils.hasMainPack(context)) {
            return Blocks.BARRIER.getDefaultState();
        }
        return Blocks.SCAFFOLDING.getDefaultState();
    }

    @Override
    public BlockState getPolymerBreakEventBlockState(BlockState state, PacketContext context) {
        return Blocks.OAK_PLANKS.getDefaultState();
    }
}
