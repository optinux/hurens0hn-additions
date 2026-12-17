package dev.hurens0hn.additions.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.hurens0hn.additions.Hurens0hnAdditionsMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads and saves config/hurens0hn-additions.json plus ensures custom data override folders exist.
 */
public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static volatile ModConfig current = new ModConfig();

    private ConfigManager() {
    }

    public static ModConfig get() {
        return current;
    }

    public static Path getConfigDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static Path getConfigFile() {
        return getConfigDir().resolve("hurens0hn-additions.json");
    }

    public static Path getCustomStrainsDir() {
        return getConfigDir().resolve("hurens0hn-additions").resolve("strains");
    }

    public static Path getCustomBreedingDir() {
        return getConfigDir().resolve("hurens0hn-additions").resolve("breeding");
    }

    public static void load() {
        ensureDirectories();
        Path file = getConfigFile();
        ModConfig loaded = new ModConfig();
        if (Files.exists(file)) {
            try {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                ModConfig parsed = GSON.fromJson(raw, ModConfig.class);
                if (parsed != null) {
                    loaded = parsed;
                }
            } catch (Exception e) {
                Hurens0hnAdditionsMod.LOGGER.error("Failed to read {}, falling back to defaults", file, e);
            }
        }
        loaded.sanitize();
        current = loaded;
        save(loaded);
    }

    public static void save(ModConfig config) {
        Path file = getConfigFile();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(config) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            Hurens0hnAdditionsMod.LOGGER.error("Failed to write {}", file, e);
        }
    }

    private static void ensureDirectories() {
        try {
            Files.createDirectories(getCustomStrainsDir());
            Files.createDirectories(getCustomBreedingDir());
        } catch (IOException e) {
            Hurens0hnAdditionsMod.LOGGER.warn("Could not create custom hurens0hn-additions config directories", e);
        }
    }
}
