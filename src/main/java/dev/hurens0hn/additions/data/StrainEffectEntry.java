package dev.hurens0hn.additions.data;

import java.util.Locale;

/**
 * Single JSON-configured effect entry inside a StrainDefinition.
 * Supports three kinds: "mob_effect", "attribute", and "behavior".
 */
public class StrainEffectEntry {
    public String kind = "mob_effect";
    public String effect = "";
    public String attribute = "";
    public String behavior = "";
    public int amplifier = 0;
    public double value = 0.0;
    public String operation = "add_value";
    public int durationTicks = 400;
    public int delayTicks = 0;
    public int intervalTicks = 40;
    public String message = "";

    public String normalizedKind() {
        return kind == null ? "mob_effect" : kind.trim().toLowerCase(Locale.ROOT);
    }

    public int safeDurationTicks() {
        return Math.max(20, durationTicks);
    }

    public int safeDelayTicks() {
        return Math.max(0, delayTicks);
    }

    public int safeIntervalTicks() {
        return Math.max(5, intervalTicks);
    }
}
