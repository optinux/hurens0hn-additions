package dev.hurens0hn.additions.integration;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.hurens0hn.additions.marcell.MarcellSavedData;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Overworld PersistentState holding cross-feature integration cooldowns and active beacons:
 * - Per-player "Alles Atze!" full-attire Bruzzler rain cooldown
 * - Per-socket Grill-Hotline cooldown
 * - Temporary Grillmeister OG beacon boosting nearby Atze spawns
 */
public class IntegrationSavedData extends PersistentState {
    public static final Codec<IntegrationSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("allesAtzeReadyTicks", Map.of())
                    .forGetter(s -> s.allesAtzeReadyTicks),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("grillHotlineCooldowns", Map.of())
                    .forGetter(s -> s.grillHotlineCooldowns),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("grillBeaconExpiries", Map.of())
                    .forGetter(s -> s.grillBeaconExpiries)
    ).apply(instance, IntegrationSavedData::fromSerialized));

    public static final PersistentStateType<IntegrationSavedData> TYPE = new PersistentStateType<>(
            "hurens0hn-additions_integration",
            IntegrationSavedData::new,
            CODEC,
            DataFixTypes.SAVED_DATA_MAP_DATA
    );

    private final Map<String, Long> allesAtzeReadyTicks = new HashMap<>();
    private final Map<String, Long> grillHotlineCooldowns = new HashMap<>();
    private final Map<String, Long> grillBeaconExpiries = new HashMap<>();

    public IntegrationSavedData() {
    }

    private static IntegrationSavedData fromSerialized(
            Map<String, Long> allesAtze,
            Map<String, Long> hotline,
            Map<String, Long> beacons
    ) {
        IntegrationSavedData data = new IntegrationSavedData();
        data.allesAtzeReadyTicks.putAll(allesAtze);
        data.grillHotlineCooldowns.putAll(hotline);
        data.grillBeaconExpiries.putAll(beacons);
        return data;
    }

    public static IntegrationSavedData get(MinecraftServer server) {
        ServerWorld overworld = server.getWorld(World.OVERWORLD);
        if (overworld == null) {
            return new IntegrationSavedData();
        }
        return overworld.getPersistentStateManager().getOrCreate(TYPE);
    }

    public long getAllesAtzeReadyTick(UUID playerUuid) {
        return allesAtzeReadyTicks.getOrDefault(playerUuid.toString(), 0L);
    }

    public void setAllesAtzeReadyTick(UUID playerUuid, long readyTick) {
        allesAtzeReadyTicks.put(playerUuid.toString(), readyTick);
        markDirty();
    }

    public long getGrillHotlineCooldownRemaining(RegistryKey<World> dim, BlockPos pos, long now) {
        String key = MarcellSavedData.blockKey(dim, pos);
        Long expires = grillHotlineCooldowns.get(key);
        if (expires == null) {
            return 0L;
        }
        if (expires <= now) {
            grillHotlineCooldowns.remove(key);
            markDirty();
            return 0L;
        }
        return expires - now;
    }

    public void setGrillHotlineCooldown(RegistryKey<World> dim, BlockPos pos, long expiresTick) {
        grillHotlineCooldowns.put(MarcellSavedData.blockKey(dim, pos), expiresTick);
        markDirty();
    }

    public void activateGrillBeacon(UUID playerUuid, long expiresTick) {
        grillBeaconExpiries.put(playerUuid.toString(), expiresTick);
        markDirty();
    }

    @Nullable
    public ServerPlayerEntity findActiveBeaconPlayer(ServerWorld world, long now) {
        Iterator<Map.Entry<String, Long>> it = grillBeaconExpiries.entrySet().iterator();
        boolean dirty = false;
        ServerPlayerEntity match = null;
        while (it.hasNext()) {
            Map.Entry<String, Long> entry = it.next();
            if (entry.getValue() <= now) {
                it.remove();
                dirty = true;
                continue;
            }
            if (match == null) {
                try {
                    UUID uuid = UUID.fromString(entry.getKey());
                    ServerPlayerEntity candidate = world.getServer().getPlayerManager().getPlayer(uuid);
                    if (candidate != null && candidate.isAlive() && candidate.getEntityWorld() == world) {
                        match = candidate;
                    }
                } catch (IllegalArgumentException ignored) {
                    it.remove();
                    dirty = true;
                }
            }
        }
        if (dirty) {
            markDirty();
        }
        return match;
    }

    public void clearExpired(long now) {
        boolean changed = grillHotlineCooldowns.entrySet().removeIf(e -> e.getValue() <= now);
        changed |= grillBeaconExpiries.entrySet().removeIf(e -> e.getValue() <= now);
        changed |= allesAtzeReadyTicks.entrySet().removeIf(e -> e.getValue() <= now);
        if (changed) {
            markDirty();
        }
    }
}
