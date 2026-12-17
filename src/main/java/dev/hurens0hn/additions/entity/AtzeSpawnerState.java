package dev.hurens0hn.additions.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

/**
 * Persistent Overworld state tracking Atze Schröder's wandering spawner countdown and ramping probability.
 */
public class AtzeSpawnerState extends PersistentState {
    public static final Codec<AtzeSpawnerState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("spawnTimer").forGetter(s -> s.spawnTimer),
            Codec.INT.fieldOf("spawnDelay").forGetter(s -> s.spawnDelay),
            Codec.INT.fieldOf("spawnChance").forGetter(s -> s.spawnChance)
    ).apply(instance, AtzeSpawnerState::new));

    public static final PersistentStateType<AtzeSpawnerState> TYPE = new PersistentStateType<>(
            "hurens0hn-additions_atze_spawner",
            AtzeSpawnerState::new,
            CODEC,
            DataFixTypes.SAVED_DATA_MAP_DATA
    );

    public int spawnTimer;
    public int spawnDelay;
    public int spawnChance;

    public AtzeSpawnerState() {
        this(0, 0, 0);
    }

    public AtzeSpawnerState(int spawnTimer, int spawnDelay, int spawnChance) {
        this.spawnTimer = spawnTimer;
        this.spawnDelay = spawnDelay;
        this.spawnChance = spawnChance;
    }

    public static AtzeSpawnerState get(ServerWorld overworld) {
        return overworld.getPersistentStateManager().getOrCreate(TYPE);
    }
}
