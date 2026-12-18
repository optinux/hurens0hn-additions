package dev.hurens0hn.additions.marcell;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.entity.MannequinProfileHelper;
import dev.hurens0hn.additions.entity.MarcellDavisEntity;
import dev.hurens0hn.additions.registry.ModEntities;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.PermissionHelper;
import dev.hurens0hn.additions.util.SoundPlaybackHelper;
import eu.pb4.polymer.core.api.entity.PolymerEntityUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.command.argument.EntityAnchorArgumentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Coordinates the persistent Marcell D'Avis visit state machine, startup orphan sweeps,
 * disconnect/dimension safeguards, and rate-limited polling.
 */
public final class MarcellVisitManager {
    private static final List<Identifier> ALL_MARCELL_SOUNDS = List.of(
            AssetPathsRegistry.SOUND_MARCELL_DIAL,
            AssetPathsRegistry.SOUND_MARCELL_KNOCK,
            AssetPathsRegistry.SOUND_MARCELL_HELLO,
            AssetPathsRegistry.SOUND_MARCELL_ANRUF,
            AssetPathsRegistry.SOUND_MARCELL_KUNDEN
    );

    private static volatile long lastSavedCleanupTick = 0L;

    private MarcellVisitManager() {
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(MarcellVisitManager::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(MarcellVisitManager::onServerStopping);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                onPlayerDisconnect(server, handler.getPlayer().getUuid())
        );
        ServerTickEvents.END_SERVER_TICK.register(MarcellVisitManager::tickServer);
    }

    private static void onServerStarted(MinecraftServer server) {
        MarcellSavedData data = MarcellSavedData.get(server);
        Set<UUID> validEntityIds = new HashSet<>();
        for (MarcellVisit v : data.getVisits()) {
            if (v.entityUuid != null && v.hasSpawnedPhase()) {
                validEntityIds.add(v.entityUuid);
            }
        }

        // Remove orphaned Marcell NPCs left behind from crashes or cancelled visits
        for (ServerWorld world : server.getWorlds()) {
            for (MarcellDavisEntity entity : world.getEntitiesByType(ModEntities.MARCELL_DAVIS, LivingEntity::isAlive)) {
                if (!validEntityIds.contains(entity.getUuid())) {
                    entity.discard();
                }
            }
        }
    }

    private static void onServerStopping(MinecraftServer server) {
        MarcellSavedData data = MarcellSavedData.get(server);
        for (MarcellVisit visit : data.getVisits()) {
            if (!visit.activeSoundId.isBlank()) {
                ServerWorld world = server.getWorld(visit.dimension);
                if (world != null) {
                    Vec3d center = resolveVisitPos(world, visit);
                    Identifier sid = Identifier.tryParse(visit.activeSoundId);
                    SoundPlaybackHelper.stopSoundNearby(world, center, 48.0, sid, SoundCategory.HOSTILE);
                    SoundPlaybackHelper.stopSoundNearby(world, center, 48.0, sid, SoundCategory.NEUTRAL);
                }
            }
        }
        MannequinProfileHelper.invalidateAll();
        lastSavedCleanupTick = 0L;
    }

    private static void onPlayerDisconnect(MinecraftServer server, UUID playerUuid) {
        MarcellSavedData data = MarcellSavedData.get(server);
        List<MarcellVisit> copy = new ArrayList<>(data.getVisits());
        for (MarcellVisit visit : copy) {
            if (playerUuid.equals(visit.targetUuid)) {
                if (visit.isQueued() && visit.kind != MarcellVisit.VisitKind.SOCKET_DOOR) {
                    cancelVisit(server, data, visit, false);
                } else if (visit.kind == MarcellVisit.VisitKind.PHONE_DOORLESS && visit.hasSpawnedPhase()) {
                    cancelVisit(server, data, visit, true);
                }
            }
        }
    }

    private static void tickServer(MinecraftServer server) {
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        if (!cfg.enabled) {
            return;
        }
        long now = MarcellSavedData.gameTime(server);
        MarcellSavedData data = MarcellSavedData.get(server);

        if (now - lastSavedCleanupTick >= 1200L) {
            lastSavedCleanupTick = now;
            data.clearExpiredCooldowns(now);
        }

        if (data.getVisits().isEmpty()) {
            return;
        }

        List<MarcellVisit> snapshot = new ArrayList<>(data.getVisits());
        for (MarcellVisit visit : snapshot) {
            tickVisit(server, data, visit, now, cfg);
        }
    }

    private static void tickVisit(
            MinecraftServer server,
            MarcellSavedData data,
            MarcellVisit visit,
            long now,
            ModConfig.MarcellConfig cfg
    ) {
        if (visit.state == MarcellVisit.State.QUEUED) {
            if (now >= visit.nextEventTick) {
                triggerQueuedVisit(server, data, visit, now, cfg);
            }
            return;
        }

        ServerWorld world = server.getWorld(visit.dimension);
        if (world == null) {
            cancelVisit(server, data, visit, false);
            return;
        }

        Entity rawEntity = visit.entityUuid != null ? world.getEntity(visit.entityUuid) : null;
        if (!(rawEntity instanceof MarcellDavisEntity entity) || !entity.isAlive()) {
            BlockPos checkPos = visit.outsidePos != null ? visit.outsidePos : visit.doorPos;
            boolean loaded = checkPos != null && world.isPosLoaded(checkPos);
            if (loaded || (now - visit.stateChangedTick > 2400L)) {
                cancelVisit(server, data, visit, false);
            }
            return;
        }

        // Keep door check loaded & safe
        if (visit.doorPos != null && !world.isPosLoaded(visit.doorPos)) {
            cancelVisit(server, data, visit, true);
            return;
        }

        // Cancel doorless visits cleanly if target disconnected or changed dimensions
        if (visit.kind == MarcellVisit.VisitKind.PHONE_DOORLESS && visit.state != MarcellVisit.State.ANGRY && visit.state != MarcellVisit.State.TRADED) {
            ServerPlayerEntity targetPlayer = visit.targetUuid != null ? server.getPlayerManager().getPlayer(visit.targetUuid) : null;
            if (targetPlayer == null || targetPlayer.getEntityWorld() != world) {
                cancelVisit(server, data, visit, true);
                return;
            }
        }

        // Poll door every ~5 ticks during pre-open door states
        if (visit.doorPos != null
                && isDoorWaitingState(visit.state)
                && (now % cfg.timings.pollIntervalTicks == 0L)
                && isDoorNoLongerClosed(world, visit.doorPos)) {
            triggerDoorOpened(world, entity, visit, server);
            return;
        }

        switch (visit.state) {
            case ARRIVING -> {
                if (now >= visit.nextEventTick) {
                    playKnockAtDoor(world, entity, visit, cfg);
                    visit.state = MarcellVisit.State.KNOCK_1;
                    visit.stateChangedTick = now;
                    visit.nextEventTick = now + MarcellAudioManifest.getDurationTicks("knock");
                    data.markDirty();
                }
            }
            case KNOCK_1 -> {
                if (now >= visit.nextEventTick) {
                    playVoiceFromMarcell(world, entity, visit, AssetPathsRegistry.SOUND_MARCELL_HELLO, cfg.audio.voiceRangeBlocks, cfg);
                    visit.state = MarcellVisit.State.HELLO;
                    visit.stateChangedTick = now;
                    visit.nextEventTick = now + MarcellAudioManifest.getDurationTicks("hello") + cfg.timings.pauseAfterHelloTicks;
                    data.markDirty();
                }
            }
            case HELLO -> {
                if (now >= visit.nextEventTick) {
                    playKnockAtDoor(world, entity, visit, cfg);
                    visit.state = MarcellVisit.State.KNOCK_2;
                    visit.stateChangedTick = now;
                    visit.nextEventTick = now + MarcellAudioManifest.getDurationTicks("knock");
                    data.markDirty();
                }
            }
            case KNOCK_2 -> {
                if (now >= visit.nextEventTick) {
                    visit.activeSoundId = "";
                    visit.state = MarcellVisit.State.WAITING_AT_DOOR;
                    visit.stateChangedTick = now;
                    visit.patienceExpiresTick = now + cfg.timings.patienceTicks;
                    data.markDirty();
                }
            }
            case WAITING_AT_DOOR -> {
                if (now >= visit.patienceExpiresTick) {
                    onPatienceExpired(server, world, data, entity, visit, now, cfg);
                }
            }
            case DOORLESS_HELLO -> {
                if (now >= visit.nextEventTick) {
                    visit.activeSoundId = "";
                    visit.state = MarcellVisit.State.DOORLESS_WAIT;
                    visit.stateChangedTick = now;
                    visit.patienceExpiresTick = now + cfg.timings.patienceTicks;
                    data.markDirty();
                }
            }
            case DOORLESS_WAIT -> {
                if (now % cfg.timings.pollIntervalTicks == 0L && visit.targetUuid != null) {
                    ServerPlayerEntity targetPlayer = server.getPlayerManager().getPlayer(visit.targetUuid);
                    if (targetPlayer != null && targetPlayer.getEntityWorld() == world && targetPlayer.squaredDistanceTo(entity) <= 16.0) {
                        triggerDoorOpened(world, entity, visit, server);
                        return;
                    }
                }
                if (now >= visit.patienceExpiresTick) {
                    onPatienceExpired(server, world, data, entity, visit, now, cfg);
                }
            }
            case DOOR_OPENED -> {
                if (now >= visit.nextEventTick) {
                    visit.activeSoundId = "";
                    visit.state = MarcellVisit.State.TRADING_OPEN;
                    visit.stateChangedTick = now;
                    data.markDirty();
                }
            }
            case TRADING_OPEN -> {
                if (now >= visit.patienceExpiresTick) {
                    onPatienceExpired(server, world, data, entity, visit, now, cfg);
                }
            }
            case TRADED -> {
                if (now >= visit.nextEventTick) {
                    cancelVisit(server, data, visit, true);
                }
            }
            case ANGRY -> {
                if (now >= visit.angryEndsTick) {
                    cancelVisit(server, data, visit, true);
                    return;
                }
                if (now % 15L == 0L) {
                    Vec3d eyePos = entity.getEyePos();
                    world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, eyePos.x, eyePos.y + 0.35, eyePos.z, 3, 0.35, 0.25, 0.35, 0.02);
                }
                if (entity.getTarget() == null || !entity.getTarget().isAlive()) {
                    LivingEntity nextTarget = resolveAngryTarget(world, entity, visit, null);
                    if (nextTarget != null) {
                        entity.setTarget(nextTarget);
                    }
                }
                if (now >= visit.nextKundenTick) {
                    playVoiceFromMarcell(world, entity, visit, AssetPathsRegistry.SOUND_MARCELL_KUNDEN, cfg.audio.kundenRangeBlocks, cfg);
                    visit.nextKundenTick = now + MarcellAudioManifest.getDurationTicks("kunden") + rollKundenGap(world, cfg);
                    data.markDirty();
                }
            }
            default -> {
                // QUEUED handled above
            }
        }
    }

    private static boolean isDoorWaitingState(MarcellVisit.State state) {
        return state == MarcellVisit.State.ARRIVING
                || state == MarcellVisit.State.KNOCK_1
                || state == MarcellVisit.State.HELLO
                || state == MarcellVisit.State.KNOCK_2
                || state == MarcellVisit.State.WAITING_AT_DOOR;
    }

    private static boolean isDoorNoLongerClosed(ServerWorld world, BlockPos lowerDoorPos) {
        BlockState state = world.getBlockState(lowerDoorPos);
        if (!(state.getBlock() instanceof DoorBlock)) {
            return true;
        }
        return state.get(DoorBlock.OPEN);
    }

    @Nullable
    public static MarcellVisit findVisit(MinecraftServer server, UUID visitId) {
        return MarcellSavedData.get(server).findVisit(visitId);
    }

    public static void triggerDoorOpened(ServerWorld world, MarcellDavisEntity entity, MarcellVisit visit, MinecraftServer server) {
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        MarcellSavedData data = MarcellSavedData.get(server);
        long now = MarcellSavedData.gameTime(server);

        playVoiceFromMarcell(world, entity, visit, AssetPathsRegistry.SOUND_MARCELL_ANRUF, cfg.audio.voiceRangeBlocks, cfg);
        int anrufTicks = MarcellAudioManifest.getDurationTicks("anruf");
        visit.state = MarcellVisit.State.DOOR_OPENED;
        visit.stateChangedTick = now;
        visit.nextEventTick = now + anrufTicks;
        // Reset/extend patience to full trade window after anruf finishes
        visit.patienceExpiresTick = visit.nextEventTick + cfg.timings.patienceTicks;
        data.markDirty();
    }

    public static void onTradeCompleted(MinecraftServer server, MarcellDavisEntity entity) {
        UUID visitId = entity.getVisitId();
        if (visitId == null) {
            return;
        }
        MarcellSavedData data = MarcellSavedData.get(server);
        MarcellVisit visit = data.findVisit(visitId);
        if (visit == null) {
            return;
        }
        long now = MarcellSavedData.gameTime(server);
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        if (entity.getEntityWorld() instanceof ServerWorld world) {
            stopActiveClip(world, visit, entity.getEntityPos());
        }
        entity.setAngry(false);
        visit.state = MarcellVisit.State.TRADED;
        visit.stateChangedTick = now;
        visit.nextEventTick = now + cfg.timings.postTradeLingerTicks;
        data.markDirty();
    }

    private static void onPatienceExpired(
            MinecraftServer server,
            ServerWorld world,
            MarcellSavedData data,
            MarcellDavisEntity entity,
            MarcellVisit visit,
            long now,
            ModConfig.MarcellConfig cfg
    ) {
        beginAngry(world, data, entity, visit, null, now, cfg);
    }

    public static void onEntityDamaged(ServerWorld world, MarcellDavisEntity entity, LivingEntity attacker) {
        MinecraftServer server = world.getServer();
        UUID visitId = entity.getVisitId();
        MarcellSavedData data = MarcellSavedData.get(server);
        MarcellVisit visit = visitId != null ? data.findVisit(visitId) : null;
        if (visit == null) {
            entity.setAngry(true);
            entity.setTarget(attacker);
            return;
        }
        if (visit.state == MarcellVisit.State.TRADED) {
            // Stop waiting after trade and get mad cleanly
            visit.nextEventTick = Long.MAX_VALUE;
        }
        if (visit.state != MarcellVisit.State.ANGRY) {
            beginAngry(world, data, entity, visit, attacker, MarcellSavedData.gameTime(server), ConfigManager.get().marcell);
        } else {
            entity.setTarget(attacker);
        }
    }

    public static void onEntityDied(ServerWorld world, MarcellDavisEntity entity) {
        MinecraftServer server = world.getServer();
        SoundPlaybackHelper.stopSoundsNearby(world, entity.getEntityPos(), 48.0, ALL_MARCELL_SOUNDS, null);
        UUID visitId = entity.getVisitId();
        if (visitId != null) {
            MarcellSavedData data = MarcellSavedData.get(server);
            MarcellVisit visit = data.findVisit(visitId);
            if (visit != null) {
                data.removeVisit(visitId);
            }
        }
    }

    private static void beginAngry(
            ServerWorld world,
            MarcellSavedData data,
            MarcellDavisEntity entity,
            MarcellVisit visit,
            @Nullable LivingEntity explicitAttacker,
            long now,
            ModConfig.MarcellConfig cfg
    ) {
        stopActiveClip(world, visit, entity.getEntityPos());
        entity.setCustomer(null);
        entity.setAngry(true);

        if (visit.doorPos != null && cfg.combat.openDoorsWhenAngry) {
            BlockState doorState = world.getBlockState(visit.doorPos);
            if (doorState.getBlock() instanceof DoorBlock door && !door.isOpen(doorState)) {
                door.setOpen(entity, world, doorState, visit.doorPos, true);
            }
        }

        LivingEntity target = resolveAngryTarget(world, entity, visit, explicitAttacker);
        if (target != null) {
            entity.setTarget(target);
        }

        visit.state = MarcellVisit.State.ANGRY;
        visit.stateChangedTick = now;
        visit.angryEndsTick = now + cfg.timings.angryMaxDurationTicks;

        playVoiceFromMarcell(world, entity, visit, AssetPathsRegistry.SOUND_MARCELL_KUNDEN, cfg.audio.kundenRangeBlocks, cfg);
        visit.nextKundenTick = now + MarcellAudioManifest.getDurationTicks("kunden") + rollKundenGap(world, cfg);

        Vec3d eyePos = entity.getEyePos();
        world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, eyePos.x, eyePos.y + 0.35, eyePos.z, 5, 0.35, 0.25, 0.35, 0.02);
        data.markDirty();
    }

    @Nullable
    private static LivingEntity resolveAngryTarget(
            ServerWorld world,
            MarcellDavisEntity entity,
            MarcellVisit visit,
            @Nullable LivingEntity explicitAttacker
    ) {
        if (explicitAttacker != null && explicitAttacker.isAlive() && explicitAttacker.getEntityWorld() == world) {
            if (!(explicitAttacker instanceof ServerPlayerEntity sp) || (!sp.isCreative() && !sp.isSpectator())) {
                return explicitAttacker;
            }
        }
        if (visit.targetUuid != null) {
            ServerPlayerEntity targetPlayer = world.getServer().getPlayerManager().getPlayer(visit.targetUuid);
            if (targetPlayer != null && targetPlayer.getEntityWorld() == world && targetPlayer.isAlive()
                    && !targetPlayer.isCreative() && !targetPlayer.isSpectator()) {
                return targetPlayer;
            }
        }
        ServerPlayerEntity closest = null;
        double closestSq = 24.0 * 24.0;
        for (ServerPlayerEntity candidate : world.getPlayers()) {
            if (candidate.isAlive() && !candidate.isCreative() && !candidate.isSpectator()) {
                double d = candidate.squaredDistanceTo(entity);
                if (d < closestSq) {
                    closestSq = d;
                    closest = candidate;
                }
            }
        }
        return closest;
    }

    private static int rollKundenGap(ServerWorld world, ModConfig.MarcellConfig cfg) {
        int min = cfg.timings.kundenMinGapTicks;
        int max = Math.max(min, cfg.timings.kundenMaxGapTicks);
        return min + world.getRandom().nextInt(max - min + 1);
    }

    private static void playKnockAtDoor(
            ServerWorld world,
            MarcellDavisEntity entity,
            MarcellVisit visit,
            ModConfig.MarcellConfig cfg
    ) {
        stopActiveClip(world, visit, entity.getEntityPos());
        Vec3d doorCenter = visit.doorPos != null
                ? Vec3d.ofCenter(visit.doorPos).add(0.0, 0.8, 0.0)
                : entity.getEyePos();
        entity.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, doorCenter);
        entity.swingHand(Hand.MAIN_HAND);
        SoundPlaybackHelper.playAtPosition(
                world,
                doorCenter,
                AssetPathsRegistry.SOUND_MARCELL_KNOCK,
                SoundCategory.BLOCKS,
                cfg.audio.volume,
                1.0f,
                cfg.audio.knockRangeBlocks,
                cfg.audio.onlyPlayWithServerPack
        );
        visit.activeSoundId = AssetPathsRegistry.SOUND_MARCELL_KNOCK.toString();
    }

    private static void playVoiceFromMarcell(
            ServerWorld world,
            MarcellDavisEntity entity,
            MarcellVisit visit,
            Identifier soundId,
            float rangeBlocks,
            ModConfig.MarcellConfig cfg
    ) {
        stopActiveClip(world, visit, entity.getEntityPos());
        SoundPlaybackHelper.playFromEntity(
                world,
                entity,
                soundId,
                SoundCategory.NEUTRAL,
                cfg.audio.volume,
                1.0f,
                rangeBlocks,
                cfg.audio.onlyPlayWithServerPack
        );
        visit.activeSoundId = soundId.toString();
    }

    private static void stopActiveClip(ServerWorld world, MarcellVisit visit, Vec3d center) {
        if (visit.activeSoundId == null || visit.activeSoundId.isBlank()) {
            return;
        }
        Identifier sid = Identifier.tryParse(visit.activeSoundId);
        if (sid != null) {
            SoundPlaybackHelper.stopSoundNearby(world, center, 48.0, sid, null);
        }
        visit.activeSoundId = "";
    }

    private static void triggerQueuedVisit(
            MinecraftServer server,
            MarcellSavedData data,
            MarcellVisit visit,
            long now,
            ModConfig.MarcellConfig cfg
    ) {
        if (data.countActiveVisits() >= cfg.safeguards.maxActiveVisitsGlobal) {
            visit.nextEventTick = now + 100L;
            data.markDirty();
            return;
        }

        if (visit.kind == MarcellVisit.VisitKind.SOCKET_DOOR) {
            ServerWorld world = server.getWorld(visit.dimension);
            if (world == null || visit.doorPos == null || visit.outsidePos == null
                    || !world.isPosLoaded(visit.doorPos)
                    || isDoorNoLongerClosed(world, visit.doorPos)
                    || !MarcellDoorFinder.isValidStandingSpot(world, visit.outsidePos)) {
                data.removeVisit(visit.visitId);
                return;
            }
            if (!spawnEntityAt(world, visit, visit.outsidePos, Vec3d.ofCenter(visit.doorPos).add(0, 0.6, 0), now, cfg)) {
                data.removeVisit(visit.visitId);
                return;
            }
            visit.state = MarcellVisit.State.ARRIVING;
            visit.stateChangedTick = now;
            visit.nextEventTick = now + cfg.timings.arriveSettleTicks;
            data.markDirty();
            return;
        }

        // Phone-triggered visit: look up target online right when trigger fires
        ServerPlayerEntity target = visit.targetUuid != null ? server.getPlayerManager().getPlayer(visit.targetUuid) : null;
        if (target == null
                || data.isOptedOut(target.getUuid())
                || PermissionHelper.checkBypass(target, cfg.safeguards.opsBypassByDefault)) {
            data.removeVisit(visit.visitId);
            return;
        }

        ServerWorld targetWorld = target.getEntityWorld();
        MarcellDoorFinder.DoorSearchResult search = MarcellDoorFinder.findNearestValidDoor(
                targetWorld,
                target.getBlockPos(),
                null,
                cfg.phone.doorSearchRadius,
                cfg.socket.allowIronDoors,
                doorPos -> data.isDoorBusy(targetWorld.getRegistryKey(), doorPos)
        );

        if (search.match() != null) {
            MarcellDoorFinder.DoorMatch match = search.match();
            visit.kind = MarcellVisit.VisitKind.PHONE_DOOR;
            visit.dimension = targetWorld.getRegistryKey();
            visit.doorPos = match.lowerDoorPos();
            visit.outsidePos = match.outsideStandPos();
            if (!spawnEntityAt(targetWorld, visit, visit.outsidePos, Vec3d.ofCenter(visit.doorPos).add(0, 0.6, 0), now, cfg)) {
                data.removeVisit(visit.visitId);
                return;
            }
            visit.state = MarcellVisit.State.ARRIVING;
            visit.stateChangedTick = now;
            visit.nextEventTick = now + cfg.timings.arriveSettleTicks;
            data.markDirty();
            return;
        }

        BlockPos doorlessPos = MarcellDoorFinder.findDoorlessSpawnPos(targetWorld, target);
        if (doorlessPos == null) {
            data.removeVisit(visit.visitId);
            return;
        }

        visit.kind = MarcellVisit.VisitKind.PHONE_DOORLESS;
        visit.dimension = targetWorld.getRegistryKey();
        visit.doorPos = null;
        visit.outsidePos = doorlessPos;
        MarcellDavisEntity entity = createAndSpawnEntity(targetWorld, visit, doorlessPos, target.getEyePos());
        if (entity == null) {
            data.removeVisit(visit.visitId);
            return;
        }
        visit.state = MarcellVisit.State.DOORLESS_HELLO;
        visit.stateChangedTick = now;
        playVoiceFromMarcell(targetWorld, entity, visit, AssetPathsRegistry.SOUND_MARCELL_HELLO, cfg.audio.voiceRangeBlocks, cfg);
        visit.nextEventTick = now + MarcellAudioManifest.getDurationTicks("hello");
        data.markDirty();
    }

    @Nullable
    public static MarcellVisit queuePhoneVisit(MinecraftServer server, ServerPlayerEntity caller, ServerPlayerEntity target) {
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        MarcellSavedData data = MarcellSavedData.get(server);
        long now = MarcellSavedData.gameTime(server);

        int minDelay = cfg.phone.delayMinTicks;
        int maxDelay = Math.max(minDelay, cfg.phone.delayMaxTicks);
        int delay = minDelay + caller.getEntityWorld().getRandom().nextInt(maxDelay - minDelay + 1);

        MarcellVisit visit = new MarcellVisit(
                UUID.randomUUID(),
                MarcellVisit.State.QUEUED,
                MarcellVisit.VisitKind.PHONE_DOOR,
                target.getEntityWorld().getRegistryKey()
        );
        visit.targetUuid = target.getUuid();
        visit.requesterUuid = caller.getUuid();
        visit.stateChangedTick = now;
        visit.nextEventTick = now + delay;
        data.addVisit(visit);
        data.setTargetCooldown(target.getUuid(), now + cfg.phone.targetCooldownTicks);
        return visit;
    }

    private static boolean spawnEntityAt(
            ServerWorld world,
            MarcellVisit visit,
            BlockPos standPos,
            Vec3d lookTarget,
            long now,
            ModConfig.MarcellConfig cfg
    ) {
        return createAndSpawnEntity(world, visit, standPos, lookTarget) != null;
    }

    @Nullable
    private static MarcellDavisEntity createAndSpawnEntity(
            ServerWorld world,
            MarcellVisit visit,
            BlockPos standPos,
            Vec3d lookTarget
    ) {
        MarcellDavisEntity entity = ModEntities.MARCELL_DAVIS.create(world, SpawnReason.EVENT);
        if (entity == null) {
            return null;
        }
        double sx = standPos.getX() + 0.5;
        double sy = standPos.getY();
        double sz = standPos.getZ() + 0.5;
        entity.refreshPositionAndAngles(sx, sy, sz, 0.0f, 0.0f);
        entity.applyConfigChanges();
        entity.setVisitId(visit.visitId);
        entity.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, lookTarget);

        if (!world.spawnEntity(entity)) {
            return null;
        }

        visit.entityUuid = entity.getUuid();
        spawnPoofParticles(world, entity.getEntityPos().add(0, 1.0, 0));
        return entity;
    }

    public static void cancelVisit(MinecraftServer server, MarcellSavedData data, MarcellVisit visit, boolean withPoof) {
        ServerWorld world = server.getWorld(visit.dimension);
        if (world != null) {
            Vec3d center = resolveVisitPos(world, visit);
            SoundPlaybackHelper.stopSoundsNearby(world, center, 48.0, ALL_MARCELL_SOUNDS, null);

            if (visit.entityUuid != null && world.getEntity(visit.entityUuid) instanceof MarcellDavisEntity entity) {
                entity.setCustomer(null);
                if (withPoof) {
                    spawnPoofParticles(world, entity.getEntityPos().add(0, 1.0, 0));
                }
                entity.discard();
            }
        }
        data.removeVisit(visit.visitId);
    }

    public static int clearAll(MinecraftServer server) {
        MarcellSavedData data = MarcellSavedData.get(server);
        int cleared = 0;
        for (MarcellVisit visit : new ArrayList<>(data.getVisits())) {
            cancelVisit(server, data, visit, true);
            cleared++;
        }
        for (ServerWorld world : server.getWorlds()) {
            for (MarcellDavisEntity entity : world.getEntitiesByType(ModEntities.MARCELL_DAVIS, LivingEntity::isAlive)) {
                SoundPlaybackHelper.stopSoundsNearby(world, entity.getEntityPos(), 48.0, ALL_MARCELL_SOUNDS, null);
                entity.setCustomer(null);
                spawnPoofParticles(world, entity.getEntityPos().add(0, 1.0, 0));
                entity.discard();
                cleared++;
            }
        }
        return cleared;
    }

    public static int refreshLoadedEntities(MinecraftServer server) {
        int count = 0;
        for (ServerWorld world : server.getWorlds()) {
            for (MarcellDavisEntity entity : world.getEntitiesByType(ModEntities.MARCELL_DAVIS, LivingEntity::isAlive)) {
                entity.applyConfigChanges();
                PolymerEntityUtils.refreshEntity(entity);
                count++;
            }
        }
        return count;
    }

    public static boolean isOrphanEntity(@Nullable MinecraftServer server, MarcellDavisEntity entity) {
        if (server == null) {
            return false;
        }
        UUID visitId = entity.getVisitId();
        if (visitId == null) {
            return true;
        }
        MarcellSavedData data = MarcellSavedData.get(server);
        MarcellVisit visit = data.findVisit(visitId);
        return visit == null || !entity.getUuid().equals(visit.entityUuid);
    }

    @Nullable
    public static MarcellVisit spawnInstantVisit(ServerWorld world, ServerPlayerEntity target) {
        MinecraftServer server = world.getServer();
        MarcellSavedData data = MarcellSavedData.get(server);
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        long now = MarcellSavedData.gameTime(server);

        MarcellDoorFinder.DoorSearchResult search = MarcellDoorFinder.findNearestValidDoor(
                world,
                target.getBlockPos(),
                null,
                cfg.phone.doorSearchRadius,
                cfg.socket.allowIronDoors,
                doorPos -> data.isDoorBusy(world.getRegistryKey(), doorPos)
        );

        if (search.match() != null) {
            MarcellDoorFinder.DoorMatch match = search.match();
            MarcellVisit visit = new MarcellVisit(
                    UUID.randomUUID(),
                    MarcellVisit.State.QUEUED,
                    MarcellVisit.VisitKind.PHONE_DOOR,
                    world.getRegistryKey()
            );
            visit.doorPos = match.lowerDoorPos();
            visit.outsidePos = match.outsideStandPos();
            visit.targetUuid = target.getUuid();
            visit.stateChangedTick = now;
            visit.nextEventTick = now;
            data.addVisit(visit);
            triggerQueuedVisit(server, data, visit, now, cfg);
            return visit;
        }

        BlockPos doorlessPos = MarcellDoorFinder.findDoorlessSpawnPos(world, target);
        if (doorlessPos == null) {
            return null;
        }
        MarcellVisit visit = new MarcellVisit(
                UUID.randomUUID(),
                MarcellVisit.State.DOORLESS_HELLO,
                MarcellVisit.VisitKind.PHONE_DOORLESS,
                world.getRegistryKey()
        );
        visit.outsidePos = doorlessPos;
        visit.targetUuid = target.getUuid();
        visit.stateChangedTick = now;
        MarcellDavisEntity spawned = createAndSpawnEntity(world, visit, doorlessPos, target.getEyePos());
        if (spawned == null) {
            return null;
        }
        playVoiceFromMarcell(world, spawned, visit, AssetPathsRegistry.SOUND_MARCELL_HELLO, cfg.audio.voiceRangeBlocks, cfg);
        visit.nextEventTick = now + MarcellAudioManifest.getDurationTicks("hello");
        data.addVisit(visit);
        return visit;
    }

    private static Vec3d resolveVisitPos(ServerWorld world, MarcellVisit visit) {
        if (visit.entityUuid != null) {
            Entity e = world.getEntity(visit.entityUuid);
            if (e != null) {
                return e.getEntityPos();
            }
        }
        if (visit.outsidePos != null) {
            return Vec3d.ofCenter(visit.outsidePos);
        }
        if (visit.doorPos != null) {
            return Vec3d.ofCenter(visit.doorPos);
        }
        return Vec3d.ZERO;
    }

    private static void spawnPoofParticles(ServerWorld world, Vec3d pos) {
        world.spawnParticles(ParticleTypes.POOF, pos.x, pos.y, pos.z, 14, 0.35, 0.5, 0.35, 0.04);
    }
}
