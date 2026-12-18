package dev.hurens0hn.additions.integration;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.entity.AtzeSchroederEntity;
import dev.hurens0hn.additions.entity.AtzeSpawnerManager;
import dev.hurens0hn.additions.item.BruzzlerItem;
import dev.hurens0hn.additions.marcell.MarcellSavedData;
import dev.hurens0hn.additions.registry.ModItems;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Coordinates cross-feature perks and events:
 * - "Alles Atze!" 4-piece armor set Bruzzler rain
 * - Grill-Hotline pending Atze arrivals
 * - NPC strain effect ticking & cleanup
 */
public final class IntegrationManager {
    private static final int TICK_STEP = 5;
    private static final List<BruzzlerRainShower> ACTIVE_SHOWERS = new ArrayList<>();
    private static final List<PendingHotlineAtze> PENDING_HOTLINE_ATZES = new ArrayList<>();
    private static long tickCounter = 0L;

    private IntegrationManager() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(IntegrationManager::onServerTick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity sp) {
                ACTIVE_SHOWERS.removeIf(s -> s.playerUuid.equals(sp.getUuid()));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ACTIVE_SHOWERS.removeIf(s -> s.playerUuid.equals(handler.getPlayer().getUuid()))
        );
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            ACTIVE_SHOWERS.clear();
            PENDING_HOTLINE_ATZES.clear();
            NpcStrainEffectHelper.clearAll();
            tickCounter = 0L;
        });
    }

    public static boolean isWearingFullAtzeAttire(@Nullable LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        return entity.getEquippedStack(EquipmentSlot.HEAD).isOf(ModItems.ATZE_WIG)
                && entity.getEquippedStack(EquipmentSlot.CHEST).isOf(ModItems.ATZE_RED_SHIRT)
                && entity.getEquippedStack(EquipmentSlot.LEGS).isOf(ModItems.ATZE_PANTS)
                && entity.getEquippedStack(EquipmentSlot.FEET).isOf(ModItems.ATZE_SHOES);
    }

    public static boolean isWearingAtzeDisguise(@Nullable LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        return entity.getEquippedStack(EquipmentSlot.HEAD).isOf(ModItems.ATZE_WIG)
                && entity.getEquippedStack(EquipmentSlot.CHEST).isOf(ModItems.ATZE_RED_SHIRT);
    }

    public static void scheduleHotlineAtze(ServerWorld world, BlockPos socketPos, ServerPlayerEntity caller) {
        MinecraftServer server = world.getServer();
        long now = MarcellSavedData.gameTime(server);
        int delay = 100 + world.getRandom().nextInt(101);
        PENDING_HOTLINE_ATZES.add(new PendingHotlineAtze(
                world.getRegistryKey(),
                socketPos.toImmutable(),
                caller.getUuid(),
                now + delay
        ));
    }

    private static void onServerTick(MinecraftServer server) {
        tickCounter++;
        if (tickCounter % TICK_STEP != 0L) {
            return;
        }

        NpcStrainEffectHelper.tick(server, TICK_STEP);

        ModConfig.IntegrationConfig cfg = ConfigManager.get().integration;
        if (!cfg.enabled) {
            ACTIVE_SHOWERS.clear();
            PENDING_HOTLINE_ATZES.clear();
            return;
        }

        long now = MarcellSavedData.gameTime(server);
        if (tickCounter % 1200L == 0L) {
            IntegrationSavedData.get(server).clearExpired(now);
        }
        tickPendingHotlineAtzes(server, now);
        tickActiveShowers(server);

        if (cfg.allesAtzeEnabled && tickCounter % 20L == 0L) {
            IntegrationSavedData data = IntegrationSavedData.get(server);
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                if (!player.isAlive() || player.isSpectator()) {
                    continue;
                }
                if (!isWearingFullAtzeAttire(player)) {
                    continue;
                }
                if (now >= data.getAllesAtzeReadyTick(player.getUuid()) && !hasActiveShower(player.getUuid())) {
                    triggerAllesAtze(player, data, now, cfg);
                }
            }
        }
    }

    private static boolean hasActiveShower(UUID playerUuid) {
        for (BruzzlerRainShower shower : ACTIVE_SHOWERS) {
            if (shower.playerUuid.equals(playerUuid)) {
                return true;
            }
        }
        return false;
    }

    private static void triggerAllesAtze(
            ServerPlayerEntity player,
            IntegrationSavedData data,
            long now,
            ModConfig.IntegrationConfig cfg
    ) {
        data.setAllesAtzeReadyTick(player.getUuid(), now + cfg.allesAtzeCooldownTicks);

        player.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 50, 15));
        player.networkHandler.sendPacket(new TitleS2CPacket(
                Text.translatableWithFallback("title.hurens0hn-additions.alles_atze", "Alles Atze!")
                        .formatted(Formatting.GOLD, Formatting.BOLD)
        ));
        player.networkHandler.sendPacket(new SubtitleS2CPacket(
                Text.translatableWithFallback("subtitle.hurens0hn-additions.alles_atze", "It's raining Bruzzlers!")
                        .formatted(Formatting.RED)
        ));

        ServerWorld world = player.getEntityWorld();
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.9f, 1.15f);
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.PLAYERS, 1.0f, 1.0f);

        ACTIVE_SHOWERS.add(new BruzzlerRainShower(player.getUuid(), cfg.allesAtzeBruzzlerCount, cfg.allesAtzeRainRadius));
    }

    private static void tickActiveShowers(MinecraftServer server) {
        if (ACTIVE_SHOWERS.isEmpty()) {
            return;
        }
        Iterator<BruzzlerRainShower> it = ACTIVE_SHOWERS.iterator();
        while (it.hasNext()) {
            BruzzlerRainShower shower = it.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(shower.playerUuid);
            if (player == null || !player.isAlive() || shower.remainingDrops <= 0) {
                it.remove();
                continue;
            }
            ServerWorld world = player.getEntityWorld();
            Random rand = world.getRandom();
            int batch = Math.min(2, shower.remainingDrops);
            for (int i = 0; i < batch; i++) {
                double x = player.getX();
                double z = player.getZ();
                for (int attempt = 0; attempt < 4; attempt++) {
                    double angle = rand.nextDouble() * Math.PI * 2.0;
                    double dist = 1.0 + rand.nextDouble() * Math.max(0.5, shower.radius - 1.0);
                    double candX = player.getX() + Math.cos(angle) * dist;
                    double candZ = player.getZ() + Math.sin(angle) * dist;
                    BlockPos torsoPos = BlockPos.ofFloored(candX, player.getY() + 1.0, candZ);
                    if (world.isChunkLoaded(torsoPos)
                            && world.isInBuildLimit(torsoPos)
                            && world.getBlockState(torsoPos).getCollisionShape(world, torsoPos).isEmpty()) {
                        x = candX;
                        z = candZ;
                        break;
                    }
                }
                double clearY = findClearDropHeight(world, MathHelper.floor(x), MathHelper.floor(z), player.getY() + 1.0, player.getY() + 5.2);
                double y = (x == player.getX() && z == player.getZ()) ? Math.max(player.getY() + 1.2, clearY) : clearY;

                ItemEntity drop = new ItemEntity(EntityType.ITEM, world);
                drop.setStack(BruzzlerItem.createStack(1));
                drop.setPosition(x, y, z);
                drop.setVelocity((rand.nextDouble() - 0.5) * 0.08, -0.06, (rand.nextDouble() - 0.5) * 0.08);
                drop.setPickupDelay(15);
                world.spawnEntity(drop);

                world.spawnParticles(ParticleTypes.FLAME, x, y, z, 2, 0.12, 0.12, 0.12, 0.01);
                world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, 1, 0.1, 0.1, 0.1, 0.01);
                shower.remainingDrops--;
            }
            if (shower.remainingDrops <= 0) {
                it.remove();
            }
        }
    }

    private static double findClearDropHeight(ServerWorld world, int x, int z, double minY, double maxY) {
        int startY = MathHelper.floor(minY);
        int endY = MathHelper.floor(maxY);
        int bestY = -1;
        for (int y = startY; y <= endY; y++) {
            BlockPos pos = new BlockPos(x, y, z);
            if (!world.isInBuildLimit(pos)
                    || !world.isChunkLoaded(pos)
                    || !world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
                break;
            }
            bestY = y;
        }
        return bestY >= 0 ? bestY + 0.35 : minY;
    }

    private static void tickPendingHotlineAtzes(MinecraftServer server, long now) {
        if (PENDING_HOTLINE_ATZES.isEmpty()) {
            return;
        }
        Iterator<PendingHotlineAtze> it = PENDING_HOTLINE_ATZES.iterator();
        while (it.hasNext()) {
            PendingHotlineAtze pending = it.next();
            if (now < pending.triggerTick) {
                continue;
            }
            it.remove();
            ServerWorld world = server.getWorld(pending.dimension);
            if (world == null) {
                continue;
            }
            ServerPlayerEntity caller = server.getPlayerManager().getPlayer(pending.callerUuid);
            BlockPos anchor = pending.socketPos;
            if (!world.isPosLoaded(anchor) && caller != null && caller.getEntityWorld() == world) {
                anchor = caller.getBlockPos();
            }
            BlockPos spawnPos = AtzeSpawnerManager.findSafeSurfaceNear(world, anchor, 3, 12);
            if (spawnPos == null) {
                spawnPos = anchor.up();
            }
            if (!world.isPosLoaded(spawnPos)) {
                continue;
            }
            AtzeSchroederEntity spawned = AtzeSpawnerManager.spawnManual(world, Vec3d.ofBottomCenter(spawnPos), true);
            if (spawned != null) {
                spawned.setWanderTarget(anchor);
                spawned.setPositionTarget(anchor, 16);
                world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, spawned.getX(), spawned.getY() + 1.0, spawned.getZ(), 14, 0.35, 0.45, 0.35, 0.03);
                world.playSound(null, spawned.getBlockPos(), SoundEvents.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.NEUTRAL, 1.0f, 1.0f);
                if (caller != null) {
                    caller.sendMessage(Text.translatableWithFallback(
                            "message.hurens0hn-additions.integration.hotline_atze_arrived",
                            "Atze Schröder answered the Grill-Hotline and rolled up nearby!"
                    ).formatted(Formatting.GOLD), true);
                }
            }
        }
    }

    private static final class BruzzlerRainShower {
        final UUID playerUuid;
        final double radius;
        int remainingDrops;

        BruzzlerRainShower(UUID playerUuid, int remainingDrops, double radius) {
            this.playerUuid = playerUuid;
            this.remainingDrops = remainingDrops;
            this.radius = radius;
        }
    }

    private record PendingHotlineAtze(
            RegistryKey<World> dimension,
            BlockPos socketPos,
            UUID callerUuid,
            long triggerTick
    ) {
    }
}
