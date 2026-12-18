package dev.hurens0hn.additions.entity;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.serialization.JsonOps;
import dev.hurens0hn.additions.Hurens0hnAdditionsMod;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.decoration.MannequinEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared ProfileComponent builder and cache for server-side Mannequin NPCs.
 * Supports resource-pack textures via SkinOverride and optional signed Mojang texture properties.
 */
public final class MannequinProfileHelper {
    private static final Map<Identifier, ProfileComponent> PACK_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, ProfileComponent> SIGNED_CACHE = new ConcurrentHashMap<>();

    private MannequinProfileHelper() {
    }

    public static void invalidateAll() {
        PACK_CACHE.clear();
        SIGNED_CACHE.clear();
    }

    public static ProfileComponent resolveForPlayer(
            @Nullable ServerPlayerEntity player,
            Identifier skinAssetId,
            String profileKey,
            String profileName,
            String skinTextureValue,
            String skinTextureSignature,
            boolean preferSignedSkin
    ) {
        ProfileComponent signed = getSignedProfileOrNull(profileKey, profileName, skinTextureValue, skinTextureSignature);
        boolean hasPack = player != null && PolymerResourcePackUtils.hasMainPack(player);

        if (preferSignedSkin && signed != null) {
            return signed;
        }
        if (hasPack) {
            return getPackProfile(skinAssetId);
        }
        if (signed != null) {
            return signed;
        }
        return getPackProfile(skinAssetId);
    }

    public static boolean hasPacklessSkinFallback(
            @Nullable ServerPlayerEntity player,
            String skinTextureValue,
            boolean preferSignedSkin
    ) {
        boolean hasPack = player != null && PolymerResourcePackUtils.hasMainPack(player);
        if (hasPack && !preferSignedSkin) {
            return false;
        }
        boolean hasSigned = skinTextureValue != null && !skinTextureValue.isBlank();
        return !hasSigned && !hasPack;
    }

    public static ProfileComponent getPackProfile(Identifier skinAssetId) {
        return PACK_CACHE.computeIfAbsent(skinAssetId, id -> {
            try {
                JsonObject json = new JsonObject();
                json.addProperty("texture", id.toString());
                json.addProperty("model", "wide");
                return ProfileComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            } catch (Exception e) {
                Hurens0hnAdditionsMod.LOGGER.error("Failed to build Mannequin ProfileComponent for {}", id, e);
                return MannequinEntity.DEFAULT_INFO;
            }
        });
    }

    @Nullable
    public static ProfileComponent getSignedProfileOrNull(
            String profileKey,
            String profileName,
            String textureValue,
            String textureSignature
    ) {
        if (textureValue == null || textureValue.isBlank()) {
            return null;
        }
        String cacheKey = profileKey + "|" + textureValue + "|" + (textureSignature != null ? textureSignature : "");
        return SIGNED_CACHE.computeIfAbsent(cacheKey, k -> {
            ImmutableMultimap.Builder<String, Property> builder = ImmutableMultimap.builder();
            if (textureSignature != null && !textureSignature.isBlank()) {
                builder.put("textures", new Property("textures", textureValue.trim(), textureSignature.trim()));
            } else {
                builder.put("textures", new Property("textures", textureValue.trim()));
            }
            UUID uuid = UUID.nameUUIDFromBytes(profileKey.getBytes(StandardCharsets.UTF_8));
            GameProfile gameProfile = new GameProfile(uuid, profileName, new PropertyMap(builder.build()));
            return ProfileComponent.ofStatic(gameProfile);
        });
    }
}
