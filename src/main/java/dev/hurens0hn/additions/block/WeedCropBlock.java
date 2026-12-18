package dev.hurens0hn.additions.block;

import com.mojang.serialization.MapCodec;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.PlayerJournalState;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.ItemStackUtil;
import eu.pb4.polymer.blocks.api.BlockModelType;
import eu.pb4.polymer.blocks.api.PolymerBlockResourceUtils;
import eu.pb4.polymer.blocks.api.PolymerTexturedBlock;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.BlockWithElementHolder;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.BlockBoundAttachment;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.function.BiConsumer;

/**
 * 5-stage custom crop using 1 shared Polymer empty plant state + per-block ItemDisplayElement
 * for pack clients, falling back cleanly to vanilla wheat stages for packless clients.
 */
public class WeedCropBlock extends Block implements PolymerTexturedBlock, BlockWithElementHolder, BlockEntityProvider, Fertilizable {
    public static final int MAX_AGE = 4;
    public static final IntProperty AGE = IntProperty.of("age", 0, MAX_AGE);
    public static final MapCodec<WeedCropBlock> CODEC = createCodec(WeedCropBlock::new);

    private static final int[] WHEAT_STAGE_MAP = {0, 2, 4, 6, 7};
    private static final VoxelShape[] STAGE_SHAPES = {
            Block.createColumnShape(10.0, 0.0, 4.0),
            Block.createColumnShape(12.0, 0.0, 8.0),
            Block.createColumnShape(12.0, 0.0, 12.0),
            Block.createColumnShape(14.0, 0.0, 15.0),
            Block.createColumnShape(14.0, 0.0, 16.0)
    };

    private static volatile BlockState emptyPlantState;
    private static @Nullable HarvestSeedMutator seedMutatorHook;

    @FunctionalInterface
    public interface HarvestSeedMutator {
        StrainDataComponent mutateSeed(ServerWorld world, BlockPos pos, StrainDataComponent base, @Nullable ServerPlayerEntity harvester);
    }

    public static void setHarvestSeedMutator(HarvestSeedMutator hook) {
        seedMutatorHook = hook;
    }

    public WeedCropBlock(Settings settings) {
        super(settings);
        this.setDefaultState(this.getStateManager().getDefaultState().with(AGE, 0));
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return STAGE_SHAPES[Math.min(MAX_AGE, state.get(AGE))];
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        return world.getBlockState(pos.down()).isOf(Blocks.FARMLAND);
    }

    @Override
    protected BlockState getStateForNeighborUpdate(
            BlockState state,
            WorldView world,
            ScheduledTickView tickView,
            BlockPos pos,
            Direction direction,
            BlockPos neighborPos,
            BlockState neighborState,
            Random random
    ) {
        if (!state.canPlaceAt(world, pos)) {
            return Blocks.AIR.getDefaultState();
        }
        return super.getStateForNeighborUpdate(state, world, tickView, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected boolean hasRandomTicks(BlockState state) {
        return state.get(AGE) < MAX_AGE;
    }

    @Override
    protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        int age = state.get(AGE);
        if (age >= MAX_AGE || world.getBaseLightLevel(pos, 0) < 9) {
            return;
        }
        BlockState floor = world.getBlockState(pos.down());
        if (!floor.isOf(Blocks.FARMLAND)) {
            return;
        }

        StrainDataComponent data = StrainDataComponent.DEFAULT;
        if (world.getBlockEntity(pos) instanceof WeedCropBlockEntity be) {
            data = be.getStrainData();
        }
        StrainDefinition strain = StrainManager.get(data.strainId());

        double moistureBoost = floor.get(FarmlandBlock.MOISTURE) > 0 ? 1.5 : 0.75;
        double rate = ConfigManager.get().growthSpeedMultiplier
                * Math.max(0.5, data.growthTrait())
                * (2400.0 / Math.max(400, strain.growthTicks))
                * moistureBoost;

        int bound = Math.max(2, (int) Math.round(8.0 / Math.max(0.1, rate)));
        if (random.nextInt(bound) == 0) {
            setAgeAndSync(world, pos, state, age + 1);
        }
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient() || !(world instanceof ServerWorld sw)) {
            return ActionResult.PASS;
        }
        int age = state.get(AGE);
        if (age < MAX_AGE) {
            return ActionResult.PASS;
        }

        StrainDataComponent data = StrainDataComponent.DEFAULT;
        if (sw.getBlockEntity(pos) instanceof WeedCropBlockEntity be) {
            data = be.getStrainData();
        }

        ServerPlayerEntity serverPlayer = player instanceof ServerPlayerEntity sp ? sp : null;
        dropHarvestItems(sw, pos, data, serverPlayer, true);
        setAgeAndSync(sw, pos, state, 1);
        sw.playSound(null, pos, SoundEvents.BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES, SoundCategory.BLOCKS, 1.0f, 1.1f);
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (world instanceof ServerWorld sw && sw.getBlockEntity(pos) instanceof WeedCropBlockEntity be) {
            be.markSuppressAutoDrop();
            if (!player.isCreative()) {
                ServerPlayerEntity sp = player instanceof ServerPlayerEntity serverPlayer ? serverPlayer : null;
                dropHarvestOrSeed(sw, pos, state, be.getStrainData(), sp);
            }
        }
        return super.onBreak(world, pos, state, player);
    }

    public static void dropHarvestOrSeed(ServerWorld world, BlockPos pos, BlockState state, StrainDataComponent data, @Nullable ServerPlayerEntity player) {
        int age = state.contains(AGE) ? state.get(AGE) : 0;
        if (age >= MAX_AGE) {
            dropHarvestItems(world, pos, data, player, false);
        } else {
            spawnDrop(world, pos, ItemStackUtil.createStrainStack(ModItems.WEED_SEED, data, 1));
        }
    }

    private static void dropHarvestItems(ServerWorld world, BlockPos pos, StrainDataComponent data, @Nullable ServerPlayerEntity player, boolean rightClickHarvest) {
        StrainDefinition strain = StrainManager.get(data.strainId());
        if (player != null) {
            PlayerJournalState.discover(player, strain.id);
        }
        Random rand = world.getRandom();
        int buds = Math.max(1, Math.round(strain.baseYield * Math.max(0.5f, data.yieldTrait())) + rand.nextInt(2) - (rightClickHarvest ? 0 : 0));
        spawnDrop(world, pos, ItemStackUtil.createStrainStack(ModItems.FRESH_BUD, data, buds));

        int seedCount = rightClickHarvest ? (rand.nextFloat() < 0.65f ? 1 : 0) : (1 + (rand.nextFloat() < 0.55f ? 1 : 0));
        for (int i = 0; i < seedCount; i++) {
            StrainDataComponent seedData = data;
            if (seedMutatorHook != null) {
                seedData = seedMutatorHook.mutateSeed(world, pos, data, player);
            }
            spawnDrop(world, pos, ItemStackUtil.createStrainStack(ModItems.WEED_SEED, seedData, 1));
        }
    }

    private static void spawnDrop(ServerWorld world, BlockPos pos, ItemStack stack) {
        if (!stack.isEmpty()) {
            ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5, stack);
        }
    }

    private static void setAgeAndSync(ServerWorld world, BlockPos pos, BlockState current, int newAge) {
        BlockState next = current.with(AGE, Math.max(0, Math.min(MAX_AGE, newAge)));
        world.setBlockState(pos, next, Block.NOTIFY_ALL);
        BlockBoundAttachment attachment = BlockBoundAttachment.get(world, pos);
        if (attachment != null && attachment.holder() instanceof WeedCropElementHolder holder) {
            StrainDataComponent data = world.getBlockEntity(pos) instanceof WeedCropBlockEntity be
                    ? be.getStrainData()
                    : StrainDataComponent.DEFAULT;
            holder.updateDisplay(next, data);
            holder.tick();
        }
    }

    @Override
    protected ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state, boolean includeData) {
        if (world.getBlockEntity(pos) instanceof WeedCropBlockEntity be) {
            return ItemStackUtil.createStrainStack(ModItems.WEED_SEED, be.getStrainData(), 1);
        }
        return ItemStackUtil.createStrainStack(ModItems.WEED_SEED, StrainDataComponent.DEFAULT, 1);
    }

    @Override
    public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
        return state.get(AGE) < MAX_AGE;
    }

    @Override
    public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
        int nextAge = Math.min(MAX_AGE, state.get(AGE) + 1 + random.nextInt(2));
        setAgeAndSync(world, pos, state, nextAge);
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new WeedCropBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public ElementHolder createElementHolder(ServerWorld world, BlockPos pos, BlockState initialBlockState) {
        return new WeedCropElementHolder(initialBlockState);
    }

    @Override
    public boolean tickElementHolder(ServerWorld world, BlockPos pos, BlockState initialBlockState) {
        return false;
    }

    @Override
    public BlockState getPolymerBlockState(BlockState state, PacketContext context) {
        if (PolymerResourcePackUtils.hasMainPack(context)) {
            return getEmptyPlantState();
        }
        int wheatAge = WHEAT_STAGE_MAP[Math.min(MAX_AGE, state.get(AGE))];
        return Blocks.WHEAT.getDefaultState().with(CropBlock.AGE, wheatAge);
    }

    @Override
    public BlockState getPolymerBreakEventBlockState(BlockState state, PacketContext context) {
        return Blocks.OAK_SAPLING.getDefaultState();
    }

    public static void initPolymerState() {
        getEmptyPlantState();
    }

    private static BlockState getEmptyPlantState() {
        BlockState cached = emptyPlantState;
        if (cached == null) {
            cached = PolymerBlockResourceUtils.requestEmpty(BlockModelType.PLANT_BLOCK);
            emptyPlantState = cached;
        }
        return cached;
    }
}
