package dev.hurens0hn.additions.util;

import dev.hurens0hn.additions.data.StrainDataComponent;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainTier;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Locale;

/**
 * Shared text/tooltip helpers for formatting strain names, tier badges, and inherited traits.
 */
public final class StrainTextUtil {
    public static final Style CLEAN_NON_ITALIC = Style.EMPTY.withItalic(false).withColor(Formatting.WHITE);

    private StrainTextUtil() {
    }

    public static MutableText coloredStrainName(StrainDefinition strain) {
        return Text.literal(strain.displayName).styled(s -> s.withItalic(false).withColor(strain.rgbColor()));
    }

    public static MutableText prefixedItemName(StrainDefinition strain, String suffix) {
        return coloredStrainName(strain).append(Text.literal(" " + suffix).styled(s -> s.withItalic(false).withColor(Formatting.WHITE)));
    }

    public static Text tierBadge(StrainTier tier) {
        return Text.literal("[" + tier.displayName() + "]").styled(s -> s.withItalic(false).withColor(tier.textColor()));
    }

    public static void appendStrainTooltip(List<Text> tooltip, StrainDefinition strain, StrainDataComponent data) {
        tooltip.add(Text.literal("Tier: ").formatted(Formatting.GRAY).append(tierBadge(strain.tierEnum())));
        if (!strain.flavorText.isBlank()) {
            tooltip.add(Text.literal(strain.flavorText).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
        }
        if (data != null && (data.generation() > 0
                || Math.abs(data.potencyTrait() - 1.0f) > 0.02f
                || Math.abs(data.yieldTrait() - 1.0f) > 0.02f
                || Math.abs(data.growthTrait() - 1.0f) > 0.02f)) {
            tooltip.add(Text.literal(String.format(
                    Locale.ROOT,
                    "Gen %d | Potency %.0f%% | Yield %.0f%% | Growth %.0f%%",
                    data.generation(),
                    data.potencyTrait() * 100f,
                    data.yieldTrait() * 100f,
                    data.growthTrait() * 100f
            )).formatted(Formatting.DARK_AQUA));
        }
    }
}
