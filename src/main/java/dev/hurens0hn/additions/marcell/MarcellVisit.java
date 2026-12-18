package dev.hurens0hn.additions.marcell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Serializable state snapshot for a single Marcell D'Avis visit lifecycle.
 * All timestamps are in Overworld game ticks (world.getTime()).
 */
public final class MarcellVisit {
    public enum State {
        QUEUED,
        ARRIVING,
        KNOCK_1,
        HELLO,
        KNOCK_2,
        WAITING_AT_DOOR,
        DOORLESS_HELLO,
        DOORLESS_WAIT,
        DOOR_OPENED,
        TRADING_OPEN,
        TRADED,
        ANGRY
    }

    public enum VisitKind {
        SOCKET_DOOR,
        PHONE_DOOR,
        PHONE_DOORLESS
    }

    public record Locations(
            RegistryKey<World> dimension,
            Optional<BlockPos> doorPos,
            Optional<BlockPos> outsidePos,
            Optional<BlockPos> socketPos
    ) {
        public static final Codec<Locations> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                World.CODEC.fieldOf("dimension").forGetter(Locations::dimension),
                BlockPos.CODEC.optionalFieldOf("doorPos").forGetter(Locations::doorPos),
                BlockPos.CODEC.optionalFieldOf("outsidePos").forGetter(Locations::outsidePos),
                BlockPos.CODEC.optionalFieldOf("socketPos").forGetter(Locations::socketPos)
        ).apply(instance, Locations::new));
    }

    public record Actors(
            Optional<UUID> targetUuid,
            Optional<UUID> requesterUuid,
            Optional<UUID> entityUuid
    ) {
        public static final Codec<Actors> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Uuids.CODEC.optionalFieldOf("targetUuid").forGetter(Actors::targetUuid),
                Uuids.CODEC.optionalFieldOf("requesterUuid").forGetter(Actors::requesterUuid),
                Uuids.CODEC.optionalFieldOf("entityUuid").forGetter(Actors::entityUuid)
        ).apply(instance, Actors::new));
    }

    public record Timers(
            long stateChangedTick,
            long nextEventTick,
            long patienceExpiresTick,
            long angryEndsTick,
            long nextKundenTick
    ) {
        public static final Codec<Timers> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("stateChangedTick").forGetter(Timers::stateChangedTick),
                Codec.LONG.fieldOf("nextEventTick").forGetter(Timers::nextEventTick),
                Codec.LONG.fieldOf("patienceExpiresTick").forGetter(Timers::patienceExpiresTick),
                Codec.LONG.fieldOf("angryEndsTick").forGetter(Timers::angryEndsTick),
                Codec.LONG.fieldOf("nextKundenTick").forGetter(Timers::nextKundenTick)
        ).apply(instance, Timers::new));
    }

    public record Extras(
            boolean deluxe,
            String infusedStrainId,
            List<UUID> balloonUuids,
            int discountedPrice,
            boolean atzeEncounterTriggered,
            boolean deluxeAwarded
    ) {
        public static final Extras EMPTY = new Extras(false, "", List.of(), 0, false, false);

        public static final Codec<Extras> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("deluxe", false).forGetter(Extras::deluxe),
                Codec.STRING.optionalFieldOf("infusedStrainId", "").forGetter(Extras::infusedStrainId),
                Uuids.CODEC.listOf().optionalFieldOf("balloonUuids", List.of()).forGetter(Extras::balloonUuids),
                Codec.INT.optionalFieldOf("discountedPrice", 0).forGetter(Extras::discountedPrice),
                Codec.BOOL.optionalFieldOf("atzeEncounterTriggered", false).forGetter(Extras::atzeEncounterTriggered),
                Codec.BOOL.optionalFieldOf("deluxeAwarded", false).forGetter(Extras::deluxeAwarded)
        ).apply(instance, Extras::new));
    }

    public static final Codec<MarcellVisit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Uuids.CODEC.fieldOf("visitId").forGetter(v -> v.visitId),
            Codec.STRING.fieldOf("state").forGetter(v -> v.state.name()),
            Codec.STRING.fieldOf("kind").forGetter(v -> v.kind.name()),
            Locations.CODEC.fieldOf("locations").forGetter(MarcellVisit::toLocations),
            Actors.CODEC.fieldOf("actors").forGetter(MarcellVisit::toActors),
            Timers.CODEC.fieldOf("timers").forGetter(MarcellVisit::toTimers),
            Codec.STRING.fieldOf("activeSoundId").forGetter(v -> v.activeSoundId),
            Extras.CODEC.optionalFieldOf("extras", Extras.EMPTY).forGetter(MarcellVisit::toExtras)
    ).apply(instance, MarcellVisit::fromCodec));

    public final UUID visitId;
    public State state;
    public VisitKind kind;
    public RegistryKey<World> dimension;
    @Nullable
    public BlockPos doorPos;
    @Nullable
    public BlockPos outsidePos;
    @Nullable
    public BlockPos socketPos;
    @Nullable
    public UUID targetUuid;
    @Nullable
    public UUID requesterUuid;
    @Nullable
    public UUID entityUuid;
    public long stateChangedTick;
    public long nextEventTick;
    public long patienceExpiresTick;
    public long angryEndsTick;
    public long nextKundenTick;
    public String activeSoundId = "";
    public boolean deluxe = false;
    public String infusedStrainId = "";
    public final List<UUID> balloonUuids = new ArrayList<>();
    public int discountedPrice = 0;
    public boolean atzeEncounterTriggered = false;
    public boolean deluxeAwarded = false;

    public MarcellVisit(
            UUID visitId,
            State state,
            VisitKind kind,
            RegistryKey<World> dimension
    ) {
        this.visitId = visitId;
        this.state = state;
        this.kind = kind;
        this.dimension = dimension;
    }

    private Locations toLocations() {
        return new Locations(
                dimension,
                Optional.ofNullable(doorPos),
                Optional.ofNullable(outsidePos),
                Optional.ofNullable(socketPos)
        );
    }

    private Actors toActors() {
        return new Actors(
                Optional.ofNullable(targetUuid),
                Optional.ofNullable(requesterUuid),
                Optional.ofNullable(entityUuid)
        );
    }

    private Timers toTimers() {
        return new Timers(
                stateChangedTick,
                nextEventTick,
                patienceExpiresTick,
                angryEndsTick,
                nextKundenTick
        );
    }

    private Extras toExtras() {
        return new Extras(
                deluxe,
                infusedStrainId != null ? infusedStrainId : "",
                List.copyOf(balloonUuids),
                discountedPrice,
                atzeEncounterTriggered,
                deluxeAwarded
        );
    }

    private static MarcellVisit fromCodec(
            UUID visitId,
            String stateName,
            String kindName,
            Locations loc,
            Actors actors,
            Timers timers,
            String activeSoundId,
            Extras extras
    ) {
        State st;
        try {
            st = State.valueOf(stateName);
        } catch (IllegalArgumentException ignored) {
            st = State.QUEUED;
        }
        VisitKind vk;
        try {
            vk = VisitKind.valueOf(kindName);
        } catch (IllegalArgumentException ignored) {
            vk = VisitKind.SOCKET_DOOR;
        }
        MarcellVisit v = new MarcellVisit(visitId, st, vk, loc.dimension());
        v.doorPos = loc.doorPos().orElse(null);
        v.outsidePos = loc.outsidePos().orElse(null);
        v.socketPos = loc.socketPos().orElse(null);
        v.targetUuid = actors.targetUuid().orElse(null);
        v.requesterUuid = actors.requesterUuid().orElse(null);
        v.entityUuid = actors.entityUuid().orElse(null);
        v.stateChangedTick = timers.stateChangedTick();
        v.nextEventTick = timers.nextEventTick();
        v.patienceExpiresTick = timers.patienceExpiresTick();
        v.angryEndsTick = timers.angryEndsTick();
        v.nextKundenTick = timers.nextKundenTick();
        v.activeSoundId = activeSoundId != null ? activeSoundId : "";
        if (extras != null) {
            v.deluxe = extras.deluxe();
            v.infusedStrainId = extras.infusedStrainId() != null ? extras.infusedStrainId() : "";
            if (extras.balloonUuids() != null) {
                v.balloonUuids.addAll(extras.balloonUuids());
            }
            v.discountedPrice = extras.discountedPrice();
            v.atzeEncounterTriggered = extras.atzeEncounterTriggered();
            v.deluxeAwarded = extras.deluxeAwarded();
        }
        return v;
    }

    public boolean isQueued() {
        return this.state == State.QUEUED;
    }

    public boolean hasSpawnedPhase() {
        return this.state != State.QUEUED;
    }
}
