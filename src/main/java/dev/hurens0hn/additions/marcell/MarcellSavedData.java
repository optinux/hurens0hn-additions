package dev.hurens0hn.additions.marcell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Overworld PersistentState holding Marcell D'Avis visits, per-socket/per-target cooldowns,
 * and player opt-outs across server restarts.
 */
public class MarcellSavedData extends PersistentState {
    public static final Codec<MarcellSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MarcellVisit.CODEC.listOf().fieldOf("visits").forGetter(s -> s.visits),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("blockCooldowns").forGetter(s -> s.blockCooldowns),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).fieldOf("targetCooldowns").forGetter(s -> s.targetCooldowns),
            Uuids.CODEC.listOf().fieldOf("optedOutPlayers").forGetter(s -> new ArrayList<>(s.optedOutPlayers))
    ).apply(instance, MarcellSavedData::fromSerialized));

    public static final PersistentStateType<MarcellSavedData> TYPE = new PersistentStateType<>(
            "hurens0hn-additions_marcell",
            MarcellSavedData::new,
            CODEC,
            DataFixTypes.SAVED_DATA_MAP_DATA
    );

    private final List<MarcellVisit> visits = new ArrayList<>();
    private final Map<String, Long> blockCooldowns = new HashMap<>();
    private final Map<String, Long> targetCooldowns = new HashMap<>();
    private final Set<UUID> optedOutPlayers = new LinkedHashSet<>();

    public MarcellSavedData() {
    }

    private static MarcellSavedData fromSerialized(
            List<MarcellVisit> visits,
            Map<String, Long> blockCooldowns,
            Map<String, Long> targetCooldowns,
            List<UUID> optedOut
    ) {
        MarcellSavedData data = new MarcellSavedData();
        data.visits.addAll(visits);
        data.blockCooldowns.putAll(blockCooldowns);
        data.targetCooldowns.putAll(targetCooldowns);
        data.optedOutPlayers.addAll(optedOut);
        return data;
    }

    public static MarcellSavedData get(MinecraftServer server) {
        ServerWorld overworld = server.getWorld(World.OVERWORLD);
        if (overworld == null) {
            return new MarcellSavedData();
        }
        return overworld.getPersistentStateManager().getOrCreate(TYPE);
    }

    public static long gameTime(MinecraftServer server) {
        ServerWorld overworld = server.getWorld(World.OVERWORLD);
        return overworld != null ? overworld.getTime() : 0L;
    }

    public List<MarcellVisit> getVisits() {
        return visits;
    }

    public void addVisit(MarcellVisit visit) {
        visits.add(visit);
        markDirty();
    }

    public void removeVisit(UUID visitId) {
        if (visits.removeIf(v -> v.visitId.equals(visitId))) {
            markDirty();
        }
    }

    @Nullable
    public MarcellVisit findVisit(UUID visitId) {
        for (MarcellVisit v : visits) {
            if (v.visitId.equals(visitId)) {
                return v;
            }
        }
        return null;
    }

    @Nullable
    public MarcellVisit findByEntityUuid(UUID entityUuid) {
        for (MarcellVisit v : visits) {
            if (entityUuid.equals(v.entityUuid)) {
                return v;
            }
        }
        return null;
    }

    public boolean isDoorBusy(RegistryKey<World> dim, BlockPos lowerDoorPos) {
        for (MarcellVisit v : visits) {
            if (v.dimension.equals(dim) && lowerDoorPos.equals(v.doorPos)) {
                return true;
            }
        }
        return false;
    }

    public int countActiveVisits() {
        int count = 0;
        for (MarcellVisit v : visits) {
            if (v.hasSpawnedPhase()) {
                count++;
            }
        }
        return count;
    }

    public int countQueuedVisits() {
        int count = 0;
        for (MarcellVisit v : visits) {
            if (v.isQueued()) {
                count++;
            }
        }
        return count;
    }

    public int countVisitsForPlayer(UUID playerUuid) {
        int count = 0;
        for (MarcellVisit v : visits) {
            if (playerUuid.equals(v.targetUuid)) {
                count++;
            }
        }
        return count;
    }

    public static String blockKey(RegistryKey<World> dim, BlockPos pos) {
        return dim.getValue() + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    public long getBlockCooldownRemaining(RegistryKey<World> dim, BlockPos pos, long now) {
        String key = blockKey(dim, pos);
        Long expires = blockCooldowns.get(key);
        if (expires == null) {
            return 0L;
        }
        if (expires <= now) {
            blockCooldowns.remove(key);
            markDirty();
            return 0L;
        }
        return expires - now;
    }

    public void setBlockCooldown(RegistryKey<World> dim, BlockPos pos, long expiresTick) {
        blockCooldowns.put(blockKey(dim, pos), expiresTick);
        markDirty();
    }

    public long getTargetCooldownRemaining(UUID targetUuid, long now) {
        String key = targetUuid.toString();
        Long expires = targetCooldowns.get(key);
        if (expires == null) {
            return 0L;
        }
        if (expires <= now) {
            targetCooldowns.remove(key);
            markDirty();
            return 0L;
        }
        return expires - now;
    }

    public void setTargetCooldown(UUID targetUuid, long expiresTick) {
        targetCooldowns.put(targetUuid.toString(), expiresTick);
        markDirty();
    }

    public void clearExpiredCooldowns(long now) {
        boolean changed = blockCooldowns.entrySet().removeIf(e -> e.getValue() <= now);
        changed |= targetCooldowns.entrySet().removeIf(e -> e.getValue() <= now);
        if (changed) {
            markDirty();
        }
    }

    public boolean isOptedOut(UUID uuid) {
        return optedOutPlayers.contains(uuid);
    }

    public boolean toggleOptOut(UUID uuid) {
        boolean nowOptedOut;
        if (optedOutPlayers.contains(uuid)) {
            optedOutPlayers.remove(uuid);
            nowOptedOut = false;
        } else {
            optedOutPlayers.add(uuid);
            nowOptedOut = true;
        }
        markDirty();
        return nowOptedOut;
    }

    public int getOptedOutCount() {
        return optedOutPlayers.size();
    }
}
