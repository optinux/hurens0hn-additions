package dev.hurens0hn.additions.data;

import com.mojang.serialization.Codec;
import dev.hurens0hn.additions.util.StrainTextUtil;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import net.minecraft.world.World;

import java.util.*;

/**
 * Persistent world state tracking discovered strains per player for the Strain Journal.
 */
public class PlayerJournalState extends PersistentState {
    private static final Codec<Map<String, List<String>>> MAP_CODEC =
            Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf());

    public static final Codec<PlayerJournalState> CODEC = MAP_CODEC.xmap(
            PlayerJournalState::fromSerialized,
            PlayerJournalState::toSerialized
    );

    public static final PersistentStateType<PlayerJournalState> TYPE = new PersistentStateType<>(
            "hurens0hn-additions_journal",
            PlayerJournalState::new,
            CODEC,
            DataFixTypes.SAVED_DATA_MAP_DATA
    );

    private final Map<UUID, Set<String>> discoveredByPlayer = new HashMap<>();

    public PlayerJournalState() {
    }

    private static PlayerJournalState fromSerialized(Map<String, List<String>> raw) {
        PlayerJournalState state = new PlayerJournalState();
        raw.forEach((uuidStr, list) -> {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                state.discoveredByPlayer.put(uuid, new LinkedHashSet<>(list));
            } catch (IllegalArgumentException ignored) {
            }
        });
        return state;
    }

    private Map<String, List<String>> toSerialized() {
        Map<String, List<String>> out = new HashMap<>();
        discoveredByPlayer.forEach((uuid, set) -> out.put(uuid.toString(), new ArrayList<>(set)));
        return out;
    }

    public static PlayerJournalState get(MinecraftServer server) {
        ServerWorld overworld = server.getWorld(World.OVERWORLD);
        if (overworld == null) {
            return new PlayerJournalState();
        }
        return overworld.getPersistentStateManager().getOrCreate(TYPE);
    }

    public Set<String> getDiscovered(UUID playerId) {
        Set<String> set = discoveredByPlayer.get(playerId);
        return set == null ? Set.of() : Collections.unmodifiableSet(set);
    }

    public boolean hasDiscovered(UUID playerId, String strainId) {
        Set<String> set = discoveredByPlayer.get(playerId);
        return set != null && set.contains(strainId);
    }

    public static boolean discover(ServerPlayerEntity player, String strainId) {
        MinecraftServer server = player.getEntityWorld().getServer();
        if (server == null || strainId == null || strainId.isBlank()) {
            return false;
        }
        StrainDefinition strain = StrainManager.get(strainId);
        PlayerJournalState state = get(server);
        Set<String> set = state.discoveredByPlayer.computeIfAbsent(player.getUuid(), ignored -> new LinkedHashSet<>());
        if (set.add(strain.id)) {
            state.markDirty();
            player.getEntityWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.8f, 1.3f);
            player.sendMessage(
                    Text.literal("[Strain Journal] ").formatted(Formatting.DARK_GREEN, Formatting.BOLD)
                            .append(Text.literal("Discovered ").formatted(Formatting.GREEN))
                            .append(StrainTextUtil.coloredStrainName(strain))
                            .append(Text.literal("!").formatted(Formatting.GREEN)),
                    false
            );
            return true;
        }
        return false;
    }

    public static int unlockAll(ServerPlayerEntity player) {
        MinecraftServer server = player.getEntityWorld().getServer();
        if (server == null) {
            return 0;
        }
        PlayerJournalState state = get(server);
        Set<String> set = state.discoveredByPlayer.computeIfAbsent(player.getUuid(), ignored -> new LinkedHashSet<>());
        int added = 0;
        for (StrainDefinition def : StrainManager.all()) {
            if (set.add(def.id)) {
                added++;
            }
        }
        if (added > 0) {
            state.markDirty();
        }
        return added;
    }
}
