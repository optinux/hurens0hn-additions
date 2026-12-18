package dev.hurens0hn.additions.entity;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Resolves and caches ProfileComponent definitions for Atze Schröder via shared MannequinProfileHelper.
 */
public final class AtzeProfileHelper {
    private static final String PROFILE_KEY = "hurens0hn-additions:atze_schroeder";

    private AtzeProfileHelper() {
    }

    public static void invalidate() {
        MannequinProfileHelper.invalidateAll();
    }

    public static ProfileComponent resolveForPlayer(@Nullable ServerPlayerEntity player) {
        ModConfig.AppearanceConfig cfg = ConfigManager.get().atze.appearance;
        return MannequinProfileHelper.resolveForPlayer(
                player,
                AssetPathsRegistry.ENTITY_SKIN_ATZE,
                PROFILE_KEY,
                "AtzeSchroeder",
                cfg.skinTextureValue,
                cfg.skinTextureSignature,
                cfg.preferSignedSkin
        );
    }

    public static boolean hasPacklessSkinFallback(@Nullable ServerPlayerEntity player) {
        ModConfig.AppearanceConfig cfg = ConfigManager.get().atze.appearance;
        return MannequinProfileHelper.hasPacklessSkinFallback(player, cfg.skinTextureValue, cfg.preferSignedSkin);
    }
}
