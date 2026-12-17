package dev.hurens0hn.additions.breeding;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.hurens0hn.additions.Hurens0hnAdditionsMod;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.SimpleResourceReloader;
import net.minecraft.item.ItemStack;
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
 * Loads crossbreeding rules from datapacks and config/hurens0hn-additions/breeding/*.json,
 * and computes hybrid outcomes, wild mutations, and inherited traits.
 */
public final class BreedingManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String RESOURCE_FOLDER = "hurens0hn-additions/breeding";

    private static final AtomicReference<List<BreedingRule>> DATAPACK_CACHE = new AtomicReference<>(List.of());
    private static final AtomicReference<List<BreedingRule>> RULES = new AtomicReference<>(List.of());

    private BreedingManager() {
    }

    public static void init() {
        ResourceLoader.get(ResourceType.SERVER_DATA).registerReloader(
                AssetPathsRegistry.id("breeding"),
                new SimpleResourceReloader<List<BreedingRule>>() {
                    @Override
                    protected List<BreedingRule> prepare(Store store) {
                        return loadFromResourceManager(store.getResourceManager());
                    }

                    @Override
                    protected void apply(List<BreedingRule> prepared, Store store) {
                        DATAPACK_CACHE.set(List.copyOf(prepared));
                        rebuildMergedRules();
                        Hurens0hnAdditionsMod.LOGGER.info("Loaded {} hurens0hn-additions breeding rules", RULES.get().size());
                    }
                }
        );
    }

    private static List<BreedingRule> loadFromResourceManager(ResourceManager manager) {
        List<BreedingRule> loaded = new ArrayList<>();
        Map<Identifier, Resource> resources = manager.findResources(
                RESOURCE_FOLDER,
                id -> id.getPath().endsWith(".json")
        );

        List<Map.Entry<Identifier, Resource>> sorted = new ArrayList<>(resources.entrySet());
        sorted.sort(Map.Entry.comparingByKey());

        for (Map.Entry<Identifier, Resource> entry : sorted) {
            try (InputStreamReader reader = new InputStreamReader(entry.getValue().getInputStream(), StandardCharsets.UTF_8)) {
                BreedingRule rule = GSON.fromJson(reader, BreedingRule.class);
                if (rule != null) {
                    rule.normalize();
                    if (rule.isValid()) {
                        loaded.add(rule);
                    }
                }
            } catch (Exception e) {
                Hurens0hnAdditionsMod.LOGGER.error("Failed to parse breeding rule {}", entry.getKey(), e);
            }
        }
        return loaded;
    }

    public static void reloadCustomOverrides() {
        rebuildMergedRules();
    }

    private static void rebuildMergedRules() {
        List<BreedingRule> merged = new ArrayList<>(DATAPACK_CACHE.get());
        Path dir = ConfigManager.getCustomBreedingDir();
        if (Files.isDirectory(dir)) {
            try (Stream<Path> walk = Files.list(dir)) {
                walk.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json"))
                        .sorted()
                        .forEach(path -> {
                            try {
                                String raw = Files.readString(path, StandardCharsets.UTF_8);
                                BreedingRule rule = GSON.fromJson(raw, BreedingRule.class);
                                if (rule != null) {
                                    rule.normalize();
                                    if (rule.isValid()) {
                                        merged.add(rule);
                                    }
                                }
                            } catch (Exception e) {
                                Hurens0hnAdditionsMod.LOGGER.error("Failed to load custom breeding rule {}", path, e);
                            }
                        });
            } catch (IOException e) {
                Hurens0hnAdditionsMod.LOGGER.warn("Failed to scan custom breeding folder {}", dir, e);
            }
        }
        RULES.set(Collections.unmodifiableList(merged));
    }

    public static List<BreedingRule> allRules() {
        return RULES.get();
    }

    public static List<BreedingRule> findMatchingRules(String parentA, String parentB, ItemStack catalystStack) {
        List<BreedingRule> catalystSpecific = new ArrayList<>();
        List<BreedingRule> general = new ArrayList<>();
        for (BreedingRule rule : RULES.get()) {
            if (!rule.matchesParents(parentA, parentB) || !rule.matchesCatalyst(catalystStack)) {
                continue;
            }
            if (rule.requiresCatalyst()) {
                catalystSpecific.add(rule);
            } else {
                general.add(rule);
            }
        }
        return !catalystSpecific.isEmpty() ? catalystSpecific : general;
    }

    public static StrainDataComponent breed(
            StrainDataComponent a,
            StrainDataComponent b,
            ItemStack catalystStack,
            Random random
    ) {
        BreedingCatalyst catalyst = BreedingCatalyst.fromStack(catalystStack);
        List<BreedingRule> matching = findMatchingRules(a.strainId(), b.strainId(), catalystStack);

        String childStrainId;
        boolean catalystSecret = matching.stream().anyMatch(BreedingRule::requiresCatalyst);
        double mutationChance = Math.min(0.85, ConfigManager.get().breedingMutationChance + catalyst.mutationBonus());

        if (!catalystSecret && random.nextDouble() < mutationChance) {
            // Wild mutation leans toward non-secret strains unless a catalyst is active
            childStrainId = pickMutationTarget(random, catalyst != BreedingCatalyst.NONE, a.strainId(), b.strainId());
        } else if (!matching.isEmpty()) {
            childStrainId = pickWeightedRule(matching, random).result;
        } else {
            childStrainId = random.nextBoolean() ? a.strainId() : b.strainId();
        }

        // Verify target strain exists; fallback safely if datapack omitted a custom strain
        StrainDefinition resolved = StrainManager.get(childStrainId);

        float potency = mutateTrait((a.potencyTrait() + b.potencyTrait()) * 0.5f, catalyst.potencyBonus(), random);
        float yield = mutateTrait((a.yieldTrait() + b.yieldTrait()) * 0.5f, catalyst.yieldBonus(), random);
        float growth = mutateTrait((a.growthTrait() + b.growthTrait()) * 0.5f, catalyst.growthBonus(), random);
        int gen = Math.max(a.generation(), b.generation()) + 1;

        return new StrainDataComponent(resolved.id, potency, yield, growth, gen);
    }

    private static String pickMutationTarget(Random random, boolean allowRare, String excludeA, String excludeB) {
        List<StrainDefinition> candidates = new ArrayList<>();
        for (StrainDefinition def : StrainManager.all()) {
            if (def.id.equals(excludeA) || def.id.equals(excludeB)) {
                continue;
            }
            // Keep legendary secret strains exclusive to their breeding recipes unless no others exist
            if (def.tierEnum().rank() >= 4) {
                continue;
            }
            if (!allowRare && def.tierEnum().rank() >= 3) {
                continue;
            }
            candidates.add(def);
        }
        if (candidates.isEmpty()) {
            return StrainManager.pickRandomMutation(random, excludeA, excludeB).id;
        }
        return candidates.get(random.nextInt(candidates.size())).id;
    }

    private static BreedingRule pickWeightedRule(List<BreedingRule> rules, Random random) {
        int total = 0;
        for (BreedingRule r : rules) {
            total += r.weight;
        }
        int roll = random.nextInt(Math.max(1, total));
        int cursor = 0;
        for (BreedingRule r : rules) {
            cursor += r.weight;
            if (roll < cursor) {
                return r;
            }
        }
        return rules.get(0);
    }

    private static float mutateTrait(float avg, float bonus, Random random) {
        // Triangular drift around avg in [-0.10, +0.10]
        float drift = (random.nextFloat() - random.nextFloat()) * 0.10f;
        float val = avg + bonus + drift;
        return Math.max(0.65f, Math.min(1.65f, Math.round(val * 100f) / 100f));
    }

    public static Optional<BreedingRule> findHintRuleForResult(String strainId) {
        for (BreedingRule rule : RULES.get()) {
            if (rule.result.equals(strainId)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }
}
