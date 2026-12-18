package dev.hurens0hn.additions.marcell;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.entity.AtzeSchroederEntity;
import dev.hurens0hn.additions.entity.BruzzlerProjectileEntity;
import dev.hurens0hn.additions.entity.MannequinProfileHelper;
import dev.hurens0hn.additions.entity.MarcellDavisEntity;
import dev.hurens0hn.additions.integration.IntegrationManager;
import dev.hurens0hn.additions.integration.NpcStrainEffectHelper;
import dev.hurens0hn.additions.item.BruzzlerItem;
import dev.hurens0hn.additions.item.KundenakquiseDeluxeItem;
import dev.hurens0hn.additions.registry.ModEntities;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import dev.hurens0hn.additions.util.ItemStackUtil;
import dev.hurens0hn.additions.util.PermissionHelper;
import dev.hurens0hn.additions.util.SoundPlaybackHelper;
import eu.pb4.polymer.core.api.entity.PolymerEntityUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.command.argument.EntityAnchorArgumentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.HappyGhastEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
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

    private static final double BALLOON_ADULT_SCALE = 0.2375;
    private static final int BALLOON_SOUND_MIN_INTERVAL_TICKS = 50;
    private static final int BALLOON_SOUND_INTERVAL_VARIANCE_TICKS = 21;
    private static final Map<UUID, Long> BALLOON_NEXT_SOUND_TICK = new HashMap<>();

    private static volatile long lastSavedCleanupTick = 0L;

    private MarcellVisitManager() {
    }

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(MarcellVisitManager::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(MarcellVisitManager::onServerStopping);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                onPlayerDisconnect(server, handler.getPlayer().getUuid())
        );
        ServerEntityEvents.ENTITY_LOAD.register(MarcellVisitManager::onEntityLoad);
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClient() && entity.getCommandTags().contains(BruzzlerProjectileEntity.BALLOON_TAG)) {
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(MarcellVisitManager::tickServer);
    }

    private static void onEntityLoad(Entity entity, ServerWorld world) {
        if (!(entity instanceof HappyGhastEntity ghast)
                || !ghast.getCommandTags().contains(BruzzlerProjectileEntity.BALLOON_TAG)) {
            return;
        }
        MinecraftServer server = world.getServer();
        MarcellSavedData data = MarcellSavedData.get(server);
        UUID ghastUuid = ghast.getUuid();
        for (MarcellVisit v : data.getVisits()) {
            if (v.hasSpawnedPhase() && v.balloonUuids.contains(ghastUuid)) {
                return;
            }
        }
        ghast.detachLeashWithoutDrop();
        server.execute(() -> {
            if (!ghast.isRemoved()) {
                ghast.detachLeashWithoutDrop();
                ghast.discard();
            }
        });
    }

    private static void onServerStarted(MinecraftServer server) {
        MarcellSavedData data = MarcellSavedData.get(server);
        Set<UUID> validEntityIds = new HashSet<>();
        Set<UUID> validBalloonIds = new HashSet<>();
        for (MarcellVisit v : data.getVisits()) {
            if (v.entityUuid != null && v.hasSpawnedPhase()) {
                validEntityIds.add(v.entityUuid);
                validBalloonIds.addAll(v.balloonUuids);
            }
        }

        // Remove orphaned Marcell NPCs and Happy Ghast balloons left behind from crashes or cancelled visits
        for (ServerWorld world : server.getWorlds()) {
            for (MarcellDavisEntity entity : world.getEntitiesByType(ModEntities.MARCELL_DAVIS, LivingEntity::isAlive)) {
                if (!validEntityIds.contains(entity.getUuid())) {
                    entity.discard();
                }
            }
            for (HappyGhastEntity ghast : world.getEntitiesByType(EntityType.HAPPY_GHAST, LivingEntity::isAlive)) {
                if (ghast.getCommandTags().contains(BruzzlerProjectileEntity.BALLOON_TAG)
                        && !validBalloonIds.contains(ghast.getUuid())) {
                    ghast.detachLeashWithoutDrop();
                    ghast.discard();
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
        BALLOON_NEXT_SOUND_TICK.clear();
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

        if (visit.deluxe) {
            tickBalloonGhasts(server, world, data, entity, visit, now);
        }

        if (now % 20L == 0L && !visit.atzeEncounterTriggered) {
            tickAtzeEncounter(world, data, entity, visit, now);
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
                    visit.patienceExpiresTick = now + effectivePatienceTicks(server, visit);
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
                    visit.patienceExpiresTick = now + effectivePatienceTicks(server, visit);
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

        if (visit.deluxe) {
            LivingEntity target = resolveAngryTarget(world, entity, visit, null);
            beginAngry(world, data, entity, visit, target, now, cfg);
            return;
        }

        playVoiceFromMarcell(world, entity, visit, AssetPathsRegistry.SOUND_MARCELL_ANRUF, cfg.audio.voiceRangeBlocks, cfg);
        int anrufTicks = MarcellAudioManifest.getDurationTicks("anruf");
        visit.state = MarcellVisit.State.DOOR_OPENED;
        visit.stateChangedTick = now;
        visit.nextEventTick = now + anrufTicks;
        // Reset/extend patience to full trade window after anruf finishes
        visit.patienceExpiresTick = visit.nextEventTick + effectivePatienceTicks(server, visit);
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
        if (visit.deluxe && entity.getEntityWorld() instanceof ServerWorld world) {
            entity.setCustomer(null);
            beginAngry(world, data, entity, visit, resolveAngryTarget(world, entity, visit, null), now, cfg);
            return;
        }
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
                cleanupBalloonGhasts(world, visit);
                data.removeVisit(visitId);
            }
        }
    }

    public static void onEntityRemoved(ServerWorld world, MarcellDavisEntity entity) {
        UUID visitId = entity.getVisitId();
        if (visitId == null) {
            return;
        }
        MinecraftServer server = world.getServer();
        MarcellSavedData data = MarcellSavedData.get(server);
        MarcellVisit visit = data.findVisit(visitId);
        if (visit != null) {
            SoundPlaybackHelper.stopSoundsNearby(world, entity.getEntityPos(), 48.0, ALL_MARCELL_SOUNDS, null);
            cleanupBalloonGhasts(world, visit);
            data.removeVisit(visitId);
        }
    }

    public static void onJointOffered(
            ServerWorld world,
            MarcellDavisEntity entity,
            ServerPlayerEntity player,
            ItemStack jointStack
    ) {
        ModConfig rootCfg = ConfigManager.get();
        if (entity.isDeluxe()) {
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.deluxe_unstoppable",
                    "He's in Deluxe Rampage mode — no joint can calm him now!"
            ).formatted(Formatting.RED), true);
            return;
        }

        MinecraftServer server = world.getServer();
        long now = MarcellSavedData.gameTime(server);
        MarcellSavedData data = MarcellSavedData.get(server);
        MarcellVisit visit = entity.getVisitId() != null ? data.findVisit(entity.getVisitId()) : null;

        StrainDataComponent strainData = ItemStackUtil.getStrainData(jointStack);
        StrainDefinition strain = StrainManager.get(strainData.strainId());
        if (!player.isCreative()) {
            jointStack.decrement(1);
        }

        world.spawnParticles(
                new DustParticleEffect(strain.particleRgbColor(), 1.35f),
                entity.getX(), entity.getEyeY(), entity.getZ(),
                14, 0.25, 0.25, 0.25, 0.02
        );
        world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, entity.getX(), entity.getEyeY(), entity.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
        world.playSound(null, entity.getBlockPos(), SoundEvents.ENTITY_BREEZE_INHALE, SoundCategory.NEUTRAL, 0.85f, 1.0f);

        // Secret Grillmeister OG crossover: calm Marcell and obtain red 1&1 Kundenakquise Deluxe!
        if ("grillmeister_og".equals(strain.id) && (visit == null || !visit.deluxeAwarded)) {
            if (visit != null) {
                visit.deluxeAwarded = true;
                stopActiveClip(world, visit, entity.getEntityPos());
                visit.state = MarcellVisit.State.TRADED;
                visit.stateChangedTick = now;
                visit.nextEventTick = now + 40L;
                data.markDirty();
            }
            entity.setAngry(false);
            entity.setCustomer(null);
            NpcStrainEffectHelper.applyStrainToNpc(world, entity, strain.id, 600);

            player.getInventory().offerOrDrop(KundenakquiseDeluxeItem.createStack());
            world.playSound(null, player.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.85f, 1.15f);
            world.playSound(null, entity.getBlockPos(), SoundEvents.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.NEUTRAL, 0.9f, 1.0f);
            world.spawnParticles(ParticleTypes.FLAME, entity.getX(), entity.getY() + 1.1, entity.getZ(), 18, 0.4, 0.5, 0.4, 0.05);
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.deluxe_unlocked",
                    "The Grillmeister smoke seals an upgraded deal — you received 1&1 Kundenakquise Deluxe!"
            ).formatted(Formatting.GOLD, Formatting.BOLD), false);
            return;
        }

        // Ender Skunk teleports Marcell away from your doorstep ("wrong address")
        if ("ender_skunk".equals(strain.id)) {
            teleportMarcellAway(world, entity);
            if (visit != null) {
                stopActiveClip(world, visit, entity.getEntityPos());
                visit.state = MarcellVisit.State.TRADED;
                visit.stateChangedTick = now;
                visit.nextEventTick = now + 25L;
                data.markDirty();
            }
            entity.setAngry(false);
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.marcell_ender_skunk",
                    "Wrong address! Ender Skunk warped Marcell down the street."
            ).formatted(Formatting.LIGHT_PURPLE), true);
            return;
        }

        // High-speed strains backfire — speed boost then crash without calming him
        if ("zoomies_diesel".equals(strain.id) || "dsl_16000_haze".equals(strain.id)) {
            NpcStrainEffectHelper.applyStrainToNpc(world, entity, strain.id, 400);
            player.sendMessage(Text.translatableWithFallback(
                    "message.hurens0hn-additions.integration.marcell_backfire",
                    "Careful! High-speed %s just hyped Marcell up!",
                    strain.displayName
            ).formatted(Formatting.RED), true);
            return;
        }

        // Standard calming strains: soothe anger, extend patience, apply strain reaction, discount phone
        NpcStrainEffectHelper.applyStrainToNpc(world, entity, strain.id, 600);
        entity.setAngry(false);
        int discountPrice = rootCfg.integration.jointDiscountPhonePrice;
        entity.applyOfferDiscount(discountPrice);
        if (visit != null) {
            stopActiveClip(world, visit, entity.getEntityPos());
            visit.discountedPrice = discountPrice;
            if (visit.state != MarcellVisit.State.TRADED) {
                visit.state = MarcellVisit.State.TRADING_OPEN;
                visit.stateChangedTick = now;
                visit.patienceExpiresTick = now + (effectivePatienceTicks(server, visit) * 2L);
            }
            data.markDirty();
        }
        world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, entity.getX(), entity.getEyeY(), entity.getZ(), 10, 0.35, 0.35, 0.35, 0.02);
        player.sendMessage(Text.translatableWithFallback(
                "message.hurens0hn-additions.integration.marcell_calmed",
                "Marcell chills out from the %s — patience doubled & phone discounted to %s emeralds!",
                strain.displayName,
                discountPrice
        ).formatted(Formatting.GREEN), true);
    }

    private static void teleportMarcellAway(ServerWorld world, MarcellDavisEntity entity) {
        net.minecraft.util.math.random.Random rand = world.getRandom();
        Vec3d oldPos = entity.getEntityPos();
        world.spawnParticles(ParticleTypes.PORTAL, oldPos.x, oldPos.y + 0.9, oldPos.z, 18, 0.3, 0.5, 0.3, 0.1);
        world.playSound(null, entity.getBlockPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.NEUTRAL, 0.9f, 1.0f);

        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = rand.nextDouble() * Math.PI * 2.0;
            double dist = 8.0 + rand.nextDouble() * 5.0;
            int tx = MathHelper.floor(oldPos.x + Math.cos(angle) * dist);
            int tz = MathHelper.floor(oldPos.z + Math.sin(angle) * dist);
            int baseY = MathHelper.floor(oldPos.y);
            for (int dy = 3; dy >= -3; dy--) {
                BlockPos feet = new BlockPos(tx, baseY + dy, tz);
                if (world.isChunkLoaded(feet) && MarcellDoorFinder.isValidStandingSpot(world, feet)) {
                    entity.refreshPositionAndAngles(tx + 0.5, feet.getY(), tz + 0.5, entity.getYaw(), 0.0f);
                    world.spawnParticles(ParticleTypes.PORTAL, tx + 0.5, feet.getY() + 0.9, tz + 0.5, 18, 0.3, 0.5, 0.3, 0.1);
                    world.playSound(null, feet, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.NEUTRAL, 0.9f, 1.1f);
                    return;
                }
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
            visit.state = MarcellVisit.State.ARRIVING;
            visit.stateChangedTick = now;
            visit.nextEventTick = now + cfg.timings.arriveSettleTicks;
            if (!spawnEntityAt(world, visit, visit.outsidePos, Vec3d.ofCenter(visit.doorPos).add(0, 0.6, 0), now, cfg)) {
                data.removeVisit(visit.visitId);
                return;
            }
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
            visit.state = MarcellVisit.State.ARRIVING;
            visit.stateChangedTick = now;
            visit.nextEventTick = now + cfg.timings.arriveSettleTicks;
            if (!spawnEntityAt(targetWorld, visit, visit.outsidePos, Vec3d.ofCenter(visit.doorPos).add(0, 0.6, 0), now, cfg)) {
                data.removeVisit(visit.visitId);
                return;
            }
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
        visit.state = MarcellVisit.State.DOORLESS_HELLO;
        visit.stateChangedTick = now;
        MarcellDavisEntity entity = createAndSpawnEntity(targetWorld, visit, doorlessPos, target.getEyePos());
        if (entity == null) {
            data.removeVisit(visit.visitId);
            return;
        }
        playVoiceFromMarcell(targetWorld, entity, visit, AssetPathsRegistry.SOUND_MARCELL_HELLO, cfg.audio.voiceRangeBlocks, cfg);
        visit.nextEventTick = now + MarcellAudioManifest.getDurationTicks("hello");
        data.markDirty();
    }

    @Nullable
    public static MarcellVisit queuePhoneVisit(MinecraftServer server, ServerPlayerEntity caller, ServerPlayerEntity target) {
        return queuePhoneVisit(server, caller, target, false, null);
    }

    @Nullable
    public static MarcellVisit queuePhoneVisit(
            MinecraftServer server,
            ServerPlayerEntity caller,
            ServerPlayerEntity target,
            boolean deluxe,
            @Nullable String infusedStrainId
    ) {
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
        visit.deluxe = deluxe;
        visit.infusedStrainId = infusedStrainId != null ? infusedStrainId : "";
        visit.stateChangedTick = now;
        visit.nextEventTick = now + delay;
        data.addVisit(visit);
        data.setTargetCooldown(target.getUuid(), now + cfg.phone.targetCooldownTicks);
        return visit;
    }

    public static boolean tryQueueAmbientVisit(MinecraftServer server, ServerPlayerEntity target) {
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        if (!cfg.enabled) {
            return false;
        }
        MarcellSavedData data = MarcellSavedData.get(server);
        long now = MarcellSavedData.gameTime(server);
        if (data.isOptedOut(target.getUuid())
                || PermissionHelper.checkBypass(target, cfg.safeguards.opsBypassByDefault)
                || data.getTargetCooldownRemaining(target.getUuid(), now) > 0
                || data.countVisitsForPlayer(target.getUuid()) >= cfg.safeguards.maxVisitsPerPlayer
                || data.countQueuedVisits() >= cfg.safeguards.maxQueuedVisitsGlobal) {
            return false;
        }
        int delay = 200 + target.getEntityWorld().getRandom().nextInt(401);
        MarcellVisit visit = new MarcellVisit(
                UUID.randomUUID(),
                MarcellVisit.State.QUEUED,
                MarcellVisit.VisitKind.PHONE_DOOR,
                target.getEntityWorld().getRegistryKey()
        );
        visit.targetUuid = target.getUuid();
        visit.stateChangedTick = now;
        visit.nextEventTick = now + delay;
        data.addVisit(visit);
        data.setTargetCooldown(target.getUuid(), now + cfg.phone.targetCooldownTicks);
        return true;
    }

    public static void queueHotlineWrongNumberVisit(ServerWorld world, BlockPos socketPos, ServerPlayerEntity caller) {
        ModConfig.MarcellConfig cfg = ConfigManager.get().marcell;
        MinecraftServer server = world.getServer();
        MarcellSavedData data = MarcellSavedData.get(server);
        if (!cfg.enabled
                || data.countQueuedVisits() >= cfg.safeguards.maxQueuedVisitsGlobal
                || data.countVisitsForPlayer(caller.getUuid()) >= cfg.safeguards.maxVisitsPerPlayer) {
            return;
        }
        long now = MarcellSavedData.gameTime(server);
        int delay = 200 + world.getRandom().nextInt(301);

        MarcellDoorFinder.DoorSearchResult search = MarcellDoorFinder.findNearestValidDoor(
                world,
                socketPos,
                socketPos,
                cfg.socket.doorSearchRadius,
                cfg.socket.allowIronDoors,
                doorPos -> data.isDoorBusy(world.getRegistryKey(), doorPos)
        );
        if (search.match() != null) {
            MarcellDoorFinder.DoorMatch match = search.match();
            MarcellVisit visit = new MarcellVisit(
                    UUID.randomUUID(),
                    MarcellVisit.State.QUEUED,
                    MarcellVisit.VisitKind.SOCKET_DOOR,
                    world.getRegistryKey()
            );
            visit.doorPos = match.lowerDoorPos();
            visit.outsidePos = match.outsideStandPos();
            visit.socketPos = socketPos.toImmutable();
            visit.targetUuid = caller.getUuid();
            visit.requesterUuid = caller.getUuid();
            visit.stateChangedTick = now;
            visit.nextEventTick = now + delay;
            data.addVisit(visit);
            return;
        }

        // Fall back to delayed doorless phone arrival if socket has no nearby door
        if (!data.isOptedOut(caller.getUuid()) && !PermissionHelper.checkBypass(caller, cfg.safeguards.opsBypassByDefault)) {
            MarcellVisit visit = new MarcellVisit(
                    UUID.randomUUID(),
                    MarcellVisit.State.QUEUED,
                    MarcellVisit.VisitKind.PHONE_DOOR,
                    world.getRegistryKey()
            );
            visit.socketPos = socketPos.toImmutable();
            visit.targetUuid = caller.getUuid();
            visit.requesterUuid = caller.getUuid();
            visit.stateChangedTick = now;
            visit.nextEventTick = now + delay;
            data.addVisit(visit);
        }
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
        entity.setDeluxe(visit.deluxe);
        entity.applyConfigChanges();
        entity.setVisitId(visit.visitId);
        if (visit.discountedPrice > 0) {
            entity.applyOfferDiscount(visit.discountedPrice);
        }
        entity.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, lookTarget);

        if (!world.spawnEntity(entity)) {
            return null;
        }

        visit.entityUuid = entity.getUuid();
        if (visit.deluxe) {
            spawnBalloonGhasts(world, entity, visit);
        }
        if (visit.infusedStrainId != null && !visit.infusedStrainId.isBlank()) {
            NpcStrainEffectHelper.applyStrainToNpc(world, entity, visit.infusedStrainId, 1200);
        }
        spawnPoofParticles(world, entity.getEntityPos().add(0, 1.0, 0));
        return entity;
    }

    public static void cancelVisit(MinecraftServer server, MarcellSavedData data, MarcellVisit visit, boolean withPoof) {
        ServerWorld world = server.getWorld(visit.dimension);
        if (world != null) {
            Vec3d center = resolveVisitPos(world, visit);
            SoundPlaybackHelper.stopSoundsNearby(world, center, 48.0, ALL_MARCELL_SOUNDS, null);
            cleanupBalloonGhasts(world, visit);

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
            for (HappyGhastEntity ghast : world.getEntitiesByType(EntityType.HAPPY_GHAST, LivingEntity::isAlive)) {
                if (ghast.getCommandTags().contains(BruzzlerProjectileEntity.BALLOON_TAG)) {
                    ghast.detachLeashWithoutDrop();
                    ghast.discard();
                }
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
        return spawnInstantVisit(world, target, false, null);
    }

    @Nullable
    public static MarcellVisit spawnInstantVisit(
            ServerWorld world,
            ServerPlayerEntity target,
            boolean deluxe,
            @Nullable String infusedStrainId
    ) {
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
                    MarcellVisit.State.ARRIVING,
                    MarcellVisit.VisitKind.PHONE_DOOR,
                    world.getRegistryKey()
            );
            visit.doorPos = match.lowerDoorPos();
            visit.outsidePos = match.outsideStandPos();
            visit.targetUuid = target.getUuid();
            visit.deluxe = deluxe;
            visit.infusedStrainId = infusedStrainId != null ? infusedStrainId : "";
            visit.stateChangedTick = now;
            visit.nextEventTick = now + cfg.timings.arriveSettleTicks;
            data.addVisit(visit);
            MarcellDavisEntity spawned = createAndSpawnEntity(
                    world,
                    visit,
                    match.outsideStandPos(),
                    Vec3d.ofCenter(match.lowerDoorPos()).add(0, 0.6, 0)
            );
            if (spawned == null) {
                data.removeVisit(visit.visitId);
                return null;
            }
            data.markDirty();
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
        visit.deluxe = deluxe;
        visit.infusedStrainId = infusedStrainId != null ? infusedStrainId : "";
        visit.stateChangedTick = now;
        data.addVisit(visit);
        MarcellDavisEntity spawned = createAndSpawnEntity(world, visit, doorlessPos, target.getEyePos());
        if (spawned == null) {
            data.removeVisit(visit.visitId);
            return null;
        }
        playVoiceFromMarcell(world, spawned, visit, AssetPathsRegistry.SOUND_MARCELL_HELLO, cfg.audio.voiceRangeBlocks, cfg);
        visit.nextEventTick = now + MarcellAudioManifest.getDurationTicks("hello");
        data.markDirty();
        return visit;
    }

    private static long effectivePatienceTicks(MinecraftServer server, MarcellVisit visit) {
        ModConfig root = ConfigManager.get();
        long base = root.marcell.timings.patienceTicks;
        if (!visit.deluxe && root.integration.enabled && root.integration.atzeDisguisePerksEnabled && visit.targetUuid != null) {
            ServerPlayerEntity target = server.getPlayerManager().getPlayer(visit.targetUuid);
            if (IntegrationManager.isWearingAtzeDisguise(target)) {
                return Math.max(40L, Math.round(base * root.integration.atzeDisguisePatienceMultiplier));
            }
        }
        return base;
    }

    private static void applyBalloonGhastScale(HappyGhastEntity ghast) {
        EntityAttributeInstance scale = ghast.getAttributeInstance(EntityAttributes.SCALE);
        if (scale != null && Math.abs(scale.getBaseValue() - BALLOON_ADULT_SCALE) > 1.0e-4) {
            scale.setBaseValue(BALLOON_ADULT_SCALE);
            ghast.calculateDimensions();
        }
    }

    private static void spawnBalloonGhasts(ServerWorld world, MarcellDavisEntity marcell, MarcellVisit visit) {
        cleanupBalloonGhasts(world, visit);
        ModConfig.IntegrationConfig intCfg = ConfigManager.get().integration;
        int count = Math.max(1, intCfg.deluxeBalloonCount);
        double radius = 1.65;
        long now = MarcellSavedData.gameTime(world.getServer());

        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count;
            double bx = marcell.getX() + Math.cos(angle) * radius;
            double bz = marcell.getZ() + Math.sin(angle) * radius;
            double by = clampBalloonHeight(world, bx, bz, marcell.getY() + 2.2, marcell.getY() + 3.6 + (i % 2) * 0.5);

            HappyGhastEntity ghast = EntityType.HAPPY_GHAST.create(world, SpawnReason.EVENT);
            if (ghast == null) {
                continue;
            }
            ghast.setBaby(false);
            ghast.setBreedingAge(0);
            applyBalloonGhastScale(ghast);
            ghast.setAiDisabled(true);
            ghast.setNoGravity(true);
            ghast.noClip = true;
            ghast.setVelocity(Vec3d.ZERO);
            ghast.setInvulnerable(intCfg.deluxeBalloonsInvulnerable);
            ghast.setSilent(false);
            ghast.ambientSoundChance = -ghast.getMinAmbientSoundDelay();
            ghast.addCommandTag(BruzzlerProjectileEntity.BALLOON_TAG);
            ghast.refreshPositionAndAngles(bx, by, bz, marcell.getYaw(), 0.0f);
            ghast.setBodyYaw(marcell.getYaw());
            ghast.setHeadYaw(marcell.getYaw());

            visit.balloonUuids.add(ghast.getUuid());
            if (world.spawnEntity(ghast)) {
                ghast.attachLeash(marcell, true);
                BALLOON_NEXT_SOUND_TICK.put(ghast.getUuid(), now + 10L + (i * 12L) + world.random.nextInt(15));
            } else {
                visit.balloonUuids.remove(ghast.getUuid());
            }
        }
    }

    private static void tickBalloonGhasts(
            MinecraftServer server,
            ServerWorld world,
            MarcellSavedData data,
            MarcellDavisEntity marcell,
            MarcellVisit visit,
            long now
    ) {
        ModConfig.IntegrationConfig intCfg = ConfigManager.get().integration;
        int total = visit.balloonUuids.size();
        if (total == 0) {
            if (intCfg.deluxeBalloonsInvulnerable && now % 20L == 0L && world.isPosLoaded(marcell.getBlockPos())) {
                spawnBalloonGhasts(world, marcell, visit);
                data.markDirty();
            }
            return;
        }

        int aliveCount = 0;
        double radius = 1.65;
        double orbitSpin = now * 0.04;
        for (int i = 0; i < total; i++) {
            UUID balloonId = visit.balloonUuids.get(i);
            Entity raw = world.getEntity(balloonId);
            if (!(raw instanceof HappyGhastEntity ghast) || !ghast.isAlive()) {
                BALLOON_NEXT_SOUND_TICK.remove(balloonId);
                continue;
            }
            aliveCount++;
            ghast.noClip = true;
            ghast.setNoGravity(true);
            ghast.setAiDisabled(true);
            if (ghast.isBaby()) {
                ghast.setBaby(false);
                ghast.setBreedingAge(0);
            }
            applyBalloonGhastScale(ghast);
            if (ghast.isSilent()) {
                ghast.setSilent(false);
            }
            if (ghast.getLeashHolder() != marcell) {
                ghast.attachLeash(marcell, true);
            }

            Long nextSoundTick = BALLOON_NEXT_SOUND_TICK.get(balloonId);
            if (nextSoundTick == null) {
                nextSoundTick = now + (i * 12L) + world.random.nextInt(20);
                BALLOON_NEXT_SOUND_TICK.put(balloonId, nextSoundTick);
            }
            if (now >= nextSoundTick) {
                ghast.playAmbientSound();
                ghast.ambientSoundChance = -ghast.getMinAmbientSoundDelay();
                BALLOON_NEXT_SOUND_TICK.put(
                        balloonId,
                        now + BALLOON_SOUND_MIN_INTERVAL_TICKS + world.random.nextInt(BALLOON_SOUND_INTERVAL_VARIANCE_TICKS)
                );
            }

            double angle = orbitSpin + (Math.PI * 2.0 * i) / total;
            double desiredY = marcell.getY() + 3.5 + (i % 2) * 0.5 + Math.sin(now * 0.12 + i * 1.3) * 0.3;
            double tx = marcell.getX() + Math.cos(angle) * radius;
            double tz = marcell.getZ() + Math.sin(angle) * radius;
            double ty = clampBalloonHeight(world, tx, tz, marcell.getY() + 2.1, desiredY);

            Vec3d current = ghast.getEntityPos();
            Vec3d target = new Vec3d(tx, ty, tz);
            if (current.squaredDistanceTo(target) > 100.0) {
                ghast.refreshPositionAndAngles(tx, ty, tz, marcell.getYaw(), 0.0f);
            } else {
                Vec3d next = current.lerp(target, 0.35);
                ghast.setPosition(next.x, next.y, next.z);
                ghast.setYaw(marcell.getYaw());
            }
            ghast.setVelocity(Vec3d.ZERO);
            ghast.setBodyYaw(marcell.getYaw());
            ghast.setHeadYaw(marcell.getYaw());
        }

        if (aliveCount == 0 && intCfg.deluxeBalloonsInvulnerable && now % 20L == 0L && world.isPosLoaded(marcell.getBlockPos())) {
            spawnBalloonGhasts(world, marcell, visit);
            data.markDirty();
        }
    }

    private static double clampBalloonHeight(ServerWorld world, double x, double z, double minY, double maxY) {
        int bx = MathHelper.floor(x);
        int bz = MathHelper.floor(z);
        int topY = MathHelper.floor(maxY);
        int bottomY = MathHelper.floor(minY);
        for (int y = topY; y >= bottomY; y--) {
            BlockPos pos = new BlockPos(bx, y, bz);
            if (world.isChunkLoaded(pos)
                    && world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()
                    && world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty()) {
                return y == topY ? maxY : y + 0.15;
            }
        }
        return minY;
    }

    private static void cleanupBalloonGhasts(ServerWorld world, MarcellVisit visit) {
        if (visit.balloonUuids.isEmpty()) {
            return;
        }
        for (UUID id : visit.balloonUuids) {
            BALLOON_NEXT_SOUND_TICK.remove(id);
            Entity e = world.getEntity(id);
            if (e instanceof HappyGhastEntity ghast) {
                ghast.detachLeashWithoutDrop();
                world.spawnParticles(ParticleTypes.CLOUD, ghast.getX(), ghast.getY() + 0.5, ghast.getZ(), 6, 0.25, 0.25, 0.25, 0.02);
                ghast.discard();
            }
        }
        visit.balloonUuids.clear();
    }

    private static void tickAtzeEncounter(
            ServerWorld world,
            MarcellSavedData data,
            MarcellDavisEntity marcell,
            MarcellVisit visit,
            long now
    ) {
        ModConfig.IntegrationConfig intCfg = ConfigManager.get().integration;
        if (!intCfg.enabled || !intCfg.atzeMarcellEncounterEnabled) {
            return;
        }
        List<AtzeSchroederEntity> nearbyAtzes = world.getEntitiesByClass(
                AtzeSchroederEntity.class,
                marcell.getBoundingBox().expand(12.0),
                LivingEntity::isAlive
        );
        if (nearbyAtzes.isEmpty()) {
            return;
        }

        AtzeSchroederEntity atze = nearbyAtzes.get(0);
        visit.atzeEncounterTriggered = true;
        marcell.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, atze.getEyePos());
        atze.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, marcell.getEyePos());

        world.spawnParticles(ParticleTypes.NOTE, atze.getX(), atze.getEyeY() + 0.35, atze.getZ(), 4, 0.3, 0.2, 0.3, 0.05);
        world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, atze.getX(), atze.getEyeY(), atze.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
        world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, marcell.getX(), marcell.getEyeY() + 0.3, marcell.getZ(), 4, 0.3, 0.2, 0.3, 0.02);

        ItemEntity strayBruzzler = new ItemEntity(EntityType.ITEM, world);
        strayBruzzler.setStack(BruzzlerItem.createStack(1));
        strayBruzzler.setPosition(atze.getX(), atze.getY() + 0.8, atze.getZ());
        world.spawnEntity(strayBruzzler);

        if (!visit.deluxe && (visit.state == MarcellVisit.State.WAITING_AT_DOOR
                || visit.state == MarcellVisit.State.DOORLESS_WAIT
                || visit.state == MarcellVisit.State.TRADING_OPEN)) {
            visit.patienceExpiresTick += 200L;
        }
        data.markDirty();

        Text msg = Text.translatableWithFallback(
                "message.hurens0hn-additions.integration.atze_meets_marcell",
                "Atze & Marcell lock eyes over sausages vs. DSL — Atze drops a stray Bruzzler!"
        ).formatted(Formatting.GOLD);
        for (ServerPlayerEntity sp : world.getPlayers()) {
            if (sp.squaredDistanceTo(marcell) <= 400.0) {
                sp.sendMessage(msg, true);
            }
        }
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
