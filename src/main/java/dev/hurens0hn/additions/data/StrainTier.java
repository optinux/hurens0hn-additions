package dev.hurens0hn.additions.data;

import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

import java.util.Locale;

/**
 * Rarity tier of a cannabis strain, governing UI colors, drop rarity, and breeding progression.
 */
public enum StrainTier {
    COMMON("common", "Common", Formatting.GREEN, 0x55FF55, 1),
    UNCOMMON("uncommon", "Uncommon", Formatting.AQUA, 0x55FFFF, 2),
    RARE("rare", "Rare", Formatting.LIGHT_PURPLE, 0xFF55FF, 3),
    LEGENDARY("legendary", "Legendary", Formatting.GOLD, 0xFFAA00, 4);

    private final String id;
    private final String displayName;
    private final Formatting formatting;
    private final int rgbColor;
    private final int rank;

    StrainTier(String id, String displayName, Formatting formatting, int rgbColor, int rank) {
        this.id = id;
        this.displayName = displayName;
        this.formatting = formatting;
        this.rgbColor = rgbColor;
        this.rank = rank;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public Formatting formatting() {
        return formatting;
    }

    public TextColor textColor() {
        return TextColor.fromRgb(rgbColor);
    }

    public int rank() {
        return rank;
    }

    public static StrainTier fromString(String raw) {
        if (raw == null) {
            return COMMON;
        }
        String norm = raw.trim().toLowerCase(Locale.ROOT);
        for (StrainTier tier : values()) {
            if (tier.id.equals(norm)) {
                return tier;
            }
        }
        return COMMON;
    }
}
