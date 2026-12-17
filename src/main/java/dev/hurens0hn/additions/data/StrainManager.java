package dev.hurens0hn.additions.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.hurens0hn.additions.Hurens0hnAdditionsMod;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.core.api.item.PolymerItemGroupUtils;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.SimpleResourceReloader;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * Loads strain JSON definitions from datapacks (data/<ns>/hurens0hn-additions/strains/*.json)
 * and config overrides (config/hurens0hn-additions/strains/*.json).
 */
public final class StrainManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String RESOURCE_FOLDER = "hurens0hn-additions/strains";
    private static final StrainDefinition FALLBACK = StrainDefinition.createFallback();

    private static final AtomicReference<Map<String, StrainDefinition>> DATAPACK_CACHE =
            new AtomicReference<>(Map.of());
    private static final AtomicReference<Map<String, StrainDefinition>> STRAINS =
            new AtomicReference<>(Map.of(FALLBACK.id, FALLBACK));

    private StrainManager() {
    }

    public static void init() {
        ResourceLoader.get(ResourceType.SERVER_DATA).registerReloader(
                AssetPathsRegistry.id("strains"),
                new SimpleResourceReloader<Map<String, StrainDefinition>>() {
                    @Override
                    protected Map<String, StrainDefinition> prepare(Store store) {
                        return loadFromResourceManager(store.getResourceManager());
                    }

                    @Override
                    protected void apply(Map<String, StrainDefinition> prepared, Store store) {
                        DATAPACK_CACHE.set(Collections.unmodifiableMap(new LinkedHashMap<>(prepared)));
                        rebuildMergedSnapshot();
                        Hurens0hnAdditionsMod.LOGGER.info("Loaded {} hurens0hn-additions strains", STRAINS.get().size());
                    }
                }
        );
    }

    private static Map<String, StrainDefinition> loadFromResourceManager(ResourceManager manager) {
        Map<String, StrainDefinition> loaded = new LinkedHashMap<>();
        Map<Identifier, Resource> resources = manager.findResources(
                RESOURCE_FOLDER,
                id -> id.getPath().endsWith(".json")
        );

        List<Map.Entry<Identifier, Resource>> sorted = new ArrayList<>(resources.entrySet());
        sorted.sort(Map.Entry.comparingByKey());

        for (Map.Entry<Identifier, Resource> entry : sorted) {
            Identifier id = entry.getKey();
            String fileName = id.getPath();
            String fallbackId = fileName.substring(fileName.lastIndexOf('/') + 1, fileName.length() - ".json".length());
            try (InputStreamReader reader = new InputStreamReader(entry.getValue().getInputStream(), StandardCharsets.UTF_8)) {
                StrainDefinition def = GSON.fromJson(reader, StrainDefinition.class);
                if (def != null) {
                    def.normalize(fallbackId);
                    loaded.put(def.id, def);
                }
            } catch (Exception e) {
                Hurens0hnAdditionsMod.LOGGER.error("Failed to parse strain JSON {}", id, e);
            }
        }
        return loaded;
    }

    public static void reloadCustomOverrides() {
        rebuildMergedSnapshot();
    }

    private static void rebuildMergedSnapshot() {
        Map<String, StrainDefinition> merged = new LinkedHashMap<>(DATAPACK_CACHE.get());
        loadConfigOverrides(merged);
        if (merged.isEmpty()) {
            merged.put(FALLBACK.id, FALLBACK);
        }

        // Sort deterministically by tier rank then display name
        List<StrainDefinition> list = new ArrayList<>(merged.values());
        list.sort(Comparator.comparingInt((StrainDefinition s) -> s.tierEnum().rank())
                .thenComparing(s -> s.displayName));

        Map<String, StrainDefinition> ordered = new LinkedHashMap<>();
        for (StrainDefinition def : list) {
            ordered.put(def.id, def);
        }
        STRAINS.set(Collections.unmodifiableMap(ordered));
        PolymerItemGroupUtils.invalidateItemGroupCache();
    }

    private static void loadConfigOverrides(Map<String, StrainDefinition> target) {
        Path dir = ConfigManager.getCustomStrainsDir();
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.list(dir)) {
            walk.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .forEach(path -> {
                        String fileName = path.getFileName().toString();
                        String fallbackId = fileName.substring(0, fileName.length() - ".json".length());
                        try {
                            String raw = Files.readString(path, StandardCharsets.UTF_8);
                            StrainDefinition def = GSON.fromJson(raw, StrainDefinition.class);
                            if (def != null) {
                                def.normalize(fallbackId);
                                target.put(def.id, def);
                            }
                        } catch (Exception e) {
                            Hurens0hnAdditionsMod.LOGGER.error("Failed to load custom strain override {}", path, e);
                        }
                    });
        } catch (IOException e) {
            Hurens0hnAdditionsMod.LOGGER.warn("Failed to scan custom strain folder {}", dir, e);
        }
    }

    public static StrainDefinition get(String strainId) {
        if (strainId == null || strainId.isBlank()) {
            return getDefault();
        }
        StrainDefinition found = STRAINS.get().get(strainId.trim().toLowerCase(Locale.ROOT));
        return found != null ? found : getDefault();
    }

    public static boolean exists(String strainId) {
        if (strainId == null || strainId.isBlank()) {
            return false;
        }
        return STRAINS.get().containsKey(strainId.trim().toLowerCase(Locale.ROOT));
    }

    public static StrainDefinition getDefault() {
        Map<String, StrainDefinition> map = STRAINS.get();
        StrainDefinition ditch = map.get("ditch_weed");
        if (ditch != null) {
            return ditch;
        }
        return map.values().stream().findFirst().orElse(FALLBACK);
    }

    public static Collection<StrainDefinition> all() {
        return STRAINS.get().values();
    }

    public static Set<String> allIds() {
        return STRAINS.get().keySet();
    }

    public static StrainDefinition pickRandomWildStrain(Random random) {
        int totalWeight = 0;
        List<StrainDefinition> candidates = new ArrayList<>();
        for (StrainDefinition def : STRAINS.get().values()) {
            if (def.wildDropWeight > 0) {
                candidates.add(def);
                totalWeight += def.wildDropWeight;
            }
        }
        if (candidates.isEmpty() || totalWeight <= 0) {
            return getDefault();
        }
        int roll = random.nextInt(totalWeight);
        int cursor = 0;
        for (StrainDefinition def : candidates) {
            cursor += def.wildDropWeight;
            if (roll < cursor) {
                return def;
            }
        }
        return candidates.get(0);
    }

    public static StrainDefinition pickRandomMutation(Random random, String... excludeIds) {
        Set<String> excluded = new HashSet<>(Arrays.asList(excludeIds));
        List<StrainDefinition> pool = new ArrayList<>();
        for (StrainDefinition def : STRAINS.get().values()) {
            if (!excluded.contains(def.id)) {
                pool.add(def);
            }
        }
        if (pool.isEmpty()) {
            return getDefault();
        }
        return pool.get(random.nextInt(pool.size()));
    }
}
