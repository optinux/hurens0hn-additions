package dev.hurens0hn.additions.entity;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.serialization.JsonOps;
import dev.hurens0hn.additions.Hurens0hnAdditionsMod;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.decoration.MannequinEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Builds and caches ProfileComponent skin definitions for Atze Schröder's Mannequin representation:
 * - Server resource-pack skin (hurens0hn-additions:entity/atze_schroeder)
 * - Optional signed Mojang texture property so even packless vanilla clients see his caricature skin
 */
public final class AtzeProfileHelper {
    private static final UUID ATZE_PROFILE_UUID = UUID.nameUUIDFromBytes(
            "hurens0hn-additions:atze_schroeder".getBytes(StandardCharsets.UTF_8)
    );

    private static volatile @Nullable ProfileComponent cachedPackProfile;
    private static volatile @Nullable ProfileComponent cachedSignedProfile;
    private static volatile String cachedSignedKey = "";

    private AtzeProfileHelper() {
    }

    public static void invalidate() {
        cachedPackProfile = null;
        cachedSignedProfile = null;
        cachedSignedKey = "";
    }

    public static ProfileComponent resolveForPlayer(@Nullable ServerPlayerEntity player) {
        ModConfig.AppearanceConfig cfg = ConfigManager.get().atze.appearance;
        ProfileComponent signed = getSignedProfileOrNull(cfg);
        boolean hasPack = player != null && PolymerResourcePackUtils.hasMainPack(player);

        if (cfg.preferSignedSkin && signed != null) {
            return signed;
        }
        if (hasPack) {
            return getPackProfile();
        }
        if (signed != null) {
            return signed;
        }
        return getPackProfile();
    }

    public static boolean hasPacklessSkinFallback(@Nullable ServerPlayerEntity player) {
        ModConfig.AppearanceConfig cfg = ConfigManager.get().atze.appearance;
        boolean hasPack = player != null && PolymerResourcePackUtils.hasMainPack(player);
        if (hasPack && !cfg.preferSignedSkin) {
            return false;
        }
        return getSignedProfileOrNull(cfg) == null && !hasPack;
    }

    private static ProfileComponent getPackProfile() {
        ProfileComponent profile = cachedPackProfile;
        if (profile != null) {
            return profile;
        }
        try {
            JsonObject json = new JsonObject();
            json.addProperty("texture", AssetPathsRegistry.ENTITY_SKIN_ATZE.toString());
            json.addProperty("model", "wide");
            profile = ProfileComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        } catch (Exception e) {
            Hurens0hnAdditionsMod.LOGGER.error("Failed to build Atze Mannequin resource-pack ProfileComponent", e);
            profile = MannequinEntity.DEFAULT_INFO;
        }
        cachedPackProfile = profile;
        return profile;
    }

    @Nullable
    private static ProfileComponent getSignedProfileOrNull(ModConfig.AppearanceConfig cfg) {
        if (cfg.skinTextureValue.isBlank()) {
            return null;
        }
        String key = cfg.skinTextureValue + "|" + cfg.skinTextureSignature;
        if (key.equals(cachedSignedKey) && cachedSignedProfile != null) {
            return cachedSignedProfile;
        }
        ImmutableMultimap.Builder<String, Property> builder = ImmutableMultimap.builder();
        if (!cfg.skinTextureSignature.isBlank()) {
            builder.put("textures", new Property("textures", cfg.skinTextureValue.trim(), cfg.skinTextureSignature.trim()));
        } else {
            builder.put("textures", new Property("textures", cfg.skinTextureValue.trim()));
        }
        GameProfile gameProfile = new GameProfile(ATZE_PROFILE_UUID, "AtzeSchroeder", new PropertyMap(builder.build()));
        ProfileComponent parsed = ProfileComponent.ofStatic(gameProfile);
        cachedSignedProfile = parsed;
        cachedSignedKey = key;
        return parsed;
    }
}
