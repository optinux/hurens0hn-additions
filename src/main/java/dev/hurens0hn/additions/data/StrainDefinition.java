package dev.hurens0hn.additions.data;

import java.util.ArrayList;
import java.util.List;

/**
 * Data-driven definition of a strain loaded from datapack or config JSON.
 */
public class StrainDefinition {
    public String id = "ditch_weed";
    public String displayName = "Ditch Weed";
    public String flavorText = "Found behind the village composter.";
    public String tier = "common";
    public String color = "#5DBB63";
    public int growthTicks = 2400;
    public int baseYield = 2;
    public int wildDropWeight = 10;
    public String particleColor = "#8CE68C";
    public String smokeSound = "minecraft:entity.breeze.inhale";
    public String actionbarMessage = "";
    public String titleMessage = "";
    public List<StrainEffectEntry> effects = new ArrayList<>();

    public transient StrainTier resolvedTier = StrainTier.COMMON;
    public transient int resolvedColor = 0x5DBB63;
    public transient int resolvedParticleColor = 0x8CE68C;

    public void normalize(String fallbackId) {
        if (id == null || id.isBlank()) {
            id = fallbackId;
        }
        id = id.trim().toLowerCase();
        if (displayName == null || displayName.isBlank()) {
            displayName = id;
        }
        if (flavorText == null) {
            flavorText = "";
        }
        if (effects == null) {
            effects = new ArrayList<>();
        }
        if (smokeSound == null || smokeSound.isBlank()) {
            smokeSound = "minecraft:entity.breeze.inhale";
        }
        if (actionbarMessage == null) {
            actionbarMessage = "";
        }
        if (titleMessage == null) {
            titleMessage = "";
        }
        growthTicks = Math.max(400, growthTicks);
        baseYield = Math.max(1, Math.min(8, baseYield));
        wildDropWeight = Math.max(0, wildDropWeight);

        resolvedTier = StrainTier.fromString(tier);
        resolvedColor = parseHexColor(color, 0x5DBB63);
        resolvedParticleColor = parseHexColor(particleColor, resolvedColor);
    }

    public StrainTier tierEnum() {
        return resolvedTier != null ? resolvedTier : StrainTier.fromString(tier);
    }

    public int rgbColor() {
        return resolvedColor;
    }

    public int particleRgbColor() {
        return resolvedParticleColor;
    }

    public static int parseHexColor(String hex, int fallback) {
        if (hex == null || hex.isBlank()) {
            return fallback;
        }
        String clean = hex.trim();
        if (clean.startsWith("#")) {
            clean = clean.substring(1);
        } else if (clean.startsWith("0x") || clean.startsWith("0X")) {
            clean = clean.substring(2);
        }
        try {
            return Integer.parseInt(clean, 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public static StrainDefinition createFallback() {
        StrainDefinition def = new StrainDefinition();
        def.normalize("ditch_weed");
        return def;
    }
}
