package dev.hurens0hn.additions.block;

import com.mojang.serialization.MapCodec;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.integration.IntegrationManager;
import dev.hurens0hn.additions.integration.IntegrationSavedData;
import dev.hurens0hn.additions.marcell.MarcellDoorFinder;
import dev.hurens0hn.additions.marcell.MarcellSavedData;
import dev.hurens0hn.additions.marcell.MarcellVisit;
import dev.hurens0hn.additions.marcell.MarcellVisitManager;
import dev.hurens0hn.additions.registry.ModItems;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.PermissionHelper;
import dev.hurens0hn.additions.util.SoundPlaybackHelper;
import eu.pb4.polymer.core.api.block.PolymerBlock;
import eu.pb4.polymer.virtualentity.api.BlockWithElementHolder;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.WallMountedBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.state.StateManager;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.packettweaker.PacketContext;

import java.util.Locale;
import java.util.UUID;

/**
 * Wall- and floor-mountable "1&1 Telefonanschluss" block.
 * Non-sneak right-click dials out, scans for the nearest closed valid door once on interaction,
 * and on a configurable roll schedules a Marcell D'Avis visit.
 */
public class TelefonanschlussBlock extends WallMountedBlock implements PolymerBlock, BlockWithElementHolder {
    public static final MapCodec<TelefonanschlussBlock> CODEC = createCodec(TelefonanschlussBlock::new);

    public TelefonanschlussBlock(Settings settings) {
        super(settings);
        this.setDefaultState(this.getStateManager().getDefaultState()
                .with(FACE, BlockFace.FLOOR)
                .with(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends WallMountedBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING);
    }

    @Nullable
    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        BlockState state = super.getPlacementState(ctx);
        if (state == null || state.get(FACE) == BlockFace.CEILING) {
            return null;
        }
        return state;
    }

    @Override
    protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
        if (state.get(FACE) == BlockFace.CEILING) {
            return false;
        }
        return super.canPlaceAt(state, world, pos);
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
        if (world.isClient() || !(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity sp)) {
            return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
        }
        if (sp.isSneaking() || !stack.isOf(ModItems.BRUZZLER)) {
            return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
        }
        ModConfig rootCfg = ConfigManager.get();
        if (!rootCfg.integration.enabled || !rootCfg.integration.grillHotlineEnabled) {
            return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
        }
        if (!PermissionHelper.check(sp, PermissionHelper.MARCELL_USE, rootCfg.marcell.safeguards.useMinOpLevel)) {
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.no_permission",
                    "You don't have permission to use the 1&1 line."
            ).formatted(Formatting.RED), true);
            return ActionResult.FAIL;
        }

        MinecraftServer server = serverWorld.getServer();
        long now = MarcellSavedData.gameTime(server);
        IntegrationSavedData intData = IntegrationSavedData.get(server);
        long remaining = intData.getGrillHotlineCooldownRemaining(serverWorld.getRegistryKey(), pos, now);
        if (remaining > 0L) {
            long secs = Math.max(1L, (remaining + 19L) / 20L);
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.hotline_cooldown",
                    "Grill-Hotline busy! Wait %ss before calling Atze again.",
                    secs
            ).formatted(Formatting.YELLOW), true);
            return ActionResult.SUCCESS_SERVER;
        }

        intData.setGrillHotlineCooldown(serverWorld.getRegistryKey(), pos, now + rootCfg.integration.grillHotlineCooldownTicks);
        if (!sp.isCreative()) {
            stack.decrement(1);
        }

        SoundPlaybackHelper.playAtPosition(
                serverWorld,
                Vec3d.ofCenter(pos),
                AssetPathsRegistry.SOUND_MARCELL_DIAL,
                SoundCategory.BLOCKS,
                rootCfg.marcell.audio.volume,
                1.1f,
                rootCfg.marcell.audio.dialRangeBlocks,
                rootCfg.marcell.audio.onlyPlayWithServerPack
        );

        if (rootCfg.marcell.enabled && serverWorld.getRandom().nextDouble() < rootCfg.integration.grillHotlineWrongNumberChance) {
            MarcellVisitManager.queueHotlineWrongNumberVisit(serverWorld, pos, sp);
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.hotline_wrong_number",
                    "Wrong number! That sounded suspiciously like 1&1 instead of Atze..."
            ).formatted(Formatting.RED), true);
        } else {
            IntegrationManager.scheduleHotlineAtze(serverWorld, pos, sp);
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.hotline_connected",
                    "Dialed the Grill-Hotline! Atze Schröder is rolling up soon..."
            ).formatted(Formatting.GOLD), true);
        }
        return ActionResult.SUCCESS_SERVER;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient() || !(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity sp)) {
            return ActionResult.PASS;
        }
        if (sp.isSneaking()) {
            return ActionResult.PASS;
        }

        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        if (!cfg.enabled) {
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.disabled",
                    "The 1&1 service line is currently unavailable."
            ).formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS_SERVER;
        }

        if (!PermissionHelper.check(sp, PermissionHelper.MARCELL_USE, cfg.safeguards.useMinOpLevel)) {
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.no_permission",
                    "You don't have permission to use the 1&1 line."
            ).formatted(Formatting.RED), true);
            return ActionResult.FAIL;
        }

        MinecraftServer server = serverWorld.getServer();
        MarcellSavedData data = MarcellSavedData.get(server);
        long now = MarcellSavedData.gameTime(server);

        long remaining = data.getBlockCooldownRemaining(serverWorld.getRegistryKey(), pos, now);
        if (remaining > 0) {
            long secs = Math.max(1L, (remaining + 19L) / 20L);
            sp.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.marcell.socket_cooldown",
                    "Line busy! Wait %ss before redialing.",
                    secs
            ).formatted(Formatting.YELLOW), true);
            return ActionResult.SUCCESS_SERVER;
        }

        data.setBlockCooldown(serverWorld.getRegistryKey(), pos, now + cfg.socket.cooldownTicks);

        SoundPlaybackHelper.playAtPosition(
                serverWorld,
                Vec3d.ofCenter(pos),
                AssetPathsRegistry.SOUND_MARCELL_DIAL,
                SoundCategory.BLOCKS,
                cfg.audio.volume,
                1.0f,
                cfg.audio.dialRangeBlocks,
                cfg.audio.onlyPlayWithServerPack
        );

        MarcellDoorFinder.DoorSearchResult search = MarcellDoorFinder.findNearestValidDoor(
                serverWorld,
                pos,
                pos,
                cfg.socket.doorSearchRadius,
                cfg.socket.allowIronDoors,
                doorPos -> data.isDoorBusy(serverWorld.getRegistryKey(), doorPos)
        );

        if (search.match() == null) {
            if (search.foundDoorButBusy()) {
                sp.sendMessage(Text.translatableWithFallback(
                        "message.hurens0hn-additions.marcell.door_busy",
                        "Line busy—someone is already knocking at that door."
                ).formatted(Formatting.GRAY), true);
            } else if (search.foundDoorNoSpace()) {
                sp.sendMessage(Text.translatableWithFallback(
                        "message.hurens0hn-additions.marcell.no_door_space",
                        "No standing room outside the nearby door."
                ).formatted(Formatting.GRAY), true);
            } else {
                sp.sendMessage(Text.translatableWithFallback(
                        "message.hurens0hn-additions.marcell.no_door",
                        "Dial tone fades... no closed front door within %s blocks.",
                        String.format(Locale.ROOT, "%d", cfg.socket.doorSearchRadius)
                ).formatted(Formatting.GRAY), true);
            }
            return ActionResult.SUCCESS_SERVER;
        }

        if (data.countQueuedVisits() >= cfg.safeguards.maxQueuedVisitsGlobal
                || data.countVisitsForPlayer(sp.getUuid()) >= cfg.safeguards.maxVisitsPerPlayer) {
            return ActionResult.SUCCESS_SERVER;
        }

        if (serverWorld.getRandom().nextDouble() < cfg.socket.triggerChance) {
            MarcellDoorFinder.DoorMatch match = search.match();
            int minDelay = cfg.socket.delayMinTicks;
            int maxDelay = Math.max(minDelay, cfg.socket.delayMaxTicks);
            int delay = minDelay + serverWorld.getRandom().nextInt(maxDelay - minDelay + 1);

            MarcellVisit visit = new MarcellVisit(
                    UUID.randomUUID(),
                    MarcellVisit.State.QUEUED,
                    MarcellVisit.VisitKind.SOCKET_DOOR,
                    serverWorld.getRegistryKey()
            );
            visit.doorPos = match.lowerDoorPos();
            visit.outsidePos = match.outsideStandPos();
            visit.socketPos = pos.toImmutable();
            visit.targetUuid = sp.getUuid();
            visit.requesterUuid = sp.getUuid();
            visit.stateChangedTick = now;
            visit.nextEventTick = now + delay;
            data.addVisit(visit);
        }

        return ActionResult.SUCCESS_SERVER;
    }

    @Nullable
    @Override
    public ElementHolder createElementHolder(ServerWorld world, BlockPos pos, BlockState initialBlockState) {
        return new TelefonanschlussElementHolder(initialBlockState);
    }

    @Override
    public boolean tickElementHolder(ServerWorld world, BlockPos pos, BlockState initialBlockState) {
        return false;
    }

    @Override
    public BlockState getPolymerBlockState(BlockState state, PacketContext context) {
        BlockFace face = state.get(FACE) == BlockFace.CEILING ? BlockFace.FLOOR : state.get(FACE);
        return Blocks.STONE_BUTTON.getDefaultState()
                .with(FACE, face)
                .with(FACING, state.get(FACING))
                .with(ButtonBlock.POWERED, false);
    }

    @Override
    public BlockState getPolymerBreakEventBlockState(BlockState state, PacketContext context) {
        return Blocks.STONE_BUTTON.getDefaultState();
    }
}
