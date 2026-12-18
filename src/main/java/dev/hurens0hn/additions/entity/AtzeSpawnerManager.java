package dev.hurens0hn.additions.entity;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.integration.IntegrationSavedData;
import dev.hurens0hn.additions.integration.NpcStrainEffectHelper;
import dev.hurens0hn.additions.marcell.MarcellSavedData;
import dev.hurens0hn.additions.registry.ModEntities;
import eu.pb4.polymer.core.api.entity.PolymerEntityUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnReason;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Replicates vanilla's WanderingTraderManager overworld spawn cadence for Atze Schröder,
 * using persisted delays/probabilities and safe loaded-chunk surface placement.
 */
public final class AtzeSpawnerManager {
    private AtzeSpawnerManager() {
    }

    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            if (world.getRegistryKey() == World.OVERWORLD) {
                tickOverworld(world);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerWorld world : server.getWorlds()) {
                for (AtzeSchroederEntity entity : world.getEntitiesByType(ModEntities.ATZE_SCHROEDER, LivingEntity::isAlive)) {
                    entity.cleanupVoiceBubble();
                    NpcStrainEffectHelper.clearEntity(entity);
                }
            }
            AtzeProfileHelper.invalidate();
        });
    }

    private static void tickOverworld(ServerWorld world) {
        ModConfig.SpawningConfig cfg = ConfigManager.get().atze.spawning;
        if (!cfg.enabled) {
            return;
        }
        if (cfg.respectDoTraderSpawningGameRule && !world.getGameRules().getBoolean(GameRules.DO_TRADER_SPAWNING)) {
            return;
        }

        AtzeSpawnerState state = AtzeSpawnerState.get(world);
        if (state.spawnDelay <= 0 && state.spawnChance <= 0) {
            state.spawnTimer = cfg.spawnTimerIntervalTicks;
            state.spawnDelay = cfg.spawnDelayTicks;
            state.spawnChance = cfg.initialSpawnChancePercent;
            state.markDirty();
            return;
        }

        if (--state.spawnTimer > 0) {
            return;
        }

        state.spawnTimer = cfg.spawnTimerIntervalTicks;
        state.spawnDelay -= cfg.spawnTimerIntervalTicks;
        state.markDirty();

        if (state.spawnDelay > 0) {
            return;
        }

        state.spawnDelay = cfg.spawnDelayTicks;
        int currentChance = MathHelper.clamp(state.spawnChance, cfg.initialSpawnChancePercent, cfg.maxSpawnChancePercent);
        state.spawnChance = MathHelper.clamp(
                currentChance + cfg.spawnChanceStepPercent,
                cfg.initialSpawnChancePercent,
                cfg.maxSpawnChancePercent
        );
        state.markDirty();

        int rollChance = currentChance;
        @Nullable ServerPlayerEntity beaconPlayer = ConfigManager.get().integration.enabled
                ? IntegrationSavedData.get(world.getServer()).findActiveBeaconPlayer(world, MarcellSavedData.gameTime(world.getServer()))
                : null;
        if (beaconPlayer != null) {
            rollChance = Math.min(100, rollChance * 2);
        }

        if (world.getRandom().nextInt(100) <= rollChance && trySpawn(world, cfg, beaconPlayer)) {
            state.spawnChance = cfg.initialSpawnChancePercent;
            state.markDirty();
        }
    }

    private static boolean trySpawn(ServerWorld world, ModConfig.SpawningConfig cfg, @Nullable ServerPlayerEntity beaconPlayer) {
        if (cfg.maxConcurrent <= 0) {
            return false;
        }

        List<? extends AtzeSchroederEntity> existing = world.getEntitiesByType(ModEntities.ATZE_SCHROEDER, LivingEntity::isAlive);
        if (existing.size() >= cfg.maxConcurrent) {
            return false;
        }

        ServerPlayerEntity player = beaconPlayer != null ? beaconPlayer : world.getRandomAlivePlayer();
        if (player == null) {
            return true;
        }

        int denom = beaconPlayer != null ? Math.max(1, cfg.attemptRollDenominator / 2) : cfg.attemptRollDenominator;
        if (denom > 1 && world.getRandom().nextInt(denom) != 0) {
            return false;
        }

        BlockPos anchor = player.getBlockPos();
        BlockPos spawnPos = findSafeLoadedSurfacePos(world, anchor, cfg.minSpawnDistance, cfg.maxSpawnDistance);
        if (spawnPos == null) {
            return false;
        }
        if (world.getBiome(spawnPos).isIn(BiomeTags.WITHOUT_WANDERING_TRADER_SPAWNS)) {
            return false;
        }

        AtzeSchroederEntity spawned = ModEntities.ATZE_SCHROEDER.spawn(world, spawnPos, SpawnReason.EVENT);
        if (spawned == null) {
            return false;
        }

        spawned.applyConfigChanges();
        spawned.setDespawnDelay(cfg.lifetimeTicks);
        spawned.setWanderTarget(anchor);
        spawned.setPositionTarget(anchor, 16);

        if (cfg.broadcastArrival) {
            world.getServer().getPlayerManager().broadcast(
                    Text.translatableWithFallback(
                            "message.hurens0hn-additions.atze.arrival",
                            "Atze Schröder just rolled into the neighborhood with fresh Bruzzler!"
                    ),
                    false
            );
        }
        return true;
    }

    @Nullable
    public static BlockPos findSafeSurfaceNear(ServerWorld world, BlockPos anchor, int minDist, int maxDist) {
        return findSafeLoadedSurfacePos(world, anchor, minDist, maxDist);
    }

    @Nullable
    private static BlockPos findSafeLoadedSurfacePos(ServerWorld world, BlockPos anchor, int minDist, int maxDist) {
        Random random = world.getRandom();
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double dist = minDist + random.nextDouble() * (maxDist - minDist);
            int x = anchor.getX() + MathHelper.floor(Math.cos(angle) * dist);
            int z = anchor.getZ() + MathHelper.floor(Math.sin(angle) * dist);

            if (!world.isChunkLoaded(ChunkPos.toLong(x >> 4, z >> 4))) {
                continue;
            }
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);
            BlockPos candidate = new BlockPos(x, y, z);
            if (!SpawnLocationTypes.ON_GROUND.isSpawnPositionOk(world, candidate, ModEntities.ATZE_SCHROEDER)) {
                continue;
            }
            if (!doesNotSuffocateAt(world, candidate)) {
                continue;
            }
            return candidate;
        }
        return null;
    }

    private static boolean doesNotSuffocateAt(ServerWorld world, BlockPos pos) {
        for (BlockPos check : BlockPos.iterate(pos, pos.add(1, 2, 1))) {
            if (!world.getBlockState(check).getCollisionShape(world, check).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    public static AtzeSchroederEntity spawnManual(ServerWorld world, Vec3d pos, boolean applyNaturalLifetime) {
        AtzeSchroederEntity entity = ModEntities.ATZE_SCHROEDER.create(world, SpawnReason.COMMAND);
        if (entity == null) {
            return null;
        }
        entity.refreshPositionAndAngles(pos.x, pos.y, pos.z, world.getRandom().nextFloat() * 360.0f, 0.0f);
        entity.applyConfigChanges();
        if (applyNaturalLifetime) {
            entity.setDespawnDelay(ConfigManager.get().atze.spawning.lifetimeTicks);
        }
        if (!world.spawnEntity(entity)) {
            return null;
        }
        return entity;
    }

    public static int despawnAll(MinecraftServer server) {
        int removed = 0;
        for (ServerWorld world : server.getWorlds()) {
            List<? extends AtzeSchroederEntity> entities = world.getEntitiesByType(ModEntities.ATZE_SCHROEDER, LivingEntity::isAlive);
            for (AtzeSchroederEntity entity : entities) {
                entity.cleanupVoiceBubble();
                entity.discard();
                removed++;
            }
        }
        return removed;
    }

    public static int refreshLoadedEntities(MinecraftServer server) {
        int refreshed = 0;
        for (ServerWorld world : server.getWorlds()) {
            List<? extends AtzeSchroederEntity> entities = world.getEntitiesByType(ModEntities.ATZE_SCHROEDER, LivingEntity::isAlive);
            for (AtzeSchroederEntity entity : entities) {
                entity.applyConfigChanges();
                PolymerEntityUtils.refreshEntity(entity);
                refreshed++;
            }
        }
        return refreshed;
    }
}
