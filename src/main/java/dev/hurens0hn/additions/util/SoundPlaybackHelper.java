package dev.hurens0hn.additions.util;

import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Shared direct-holder 3D sound playback and StopSound packet helper for server-side custom sounds.
 * Sends unregistered SoundEvent entries directly so vanilla clients need no registry sync.
 */
public final class SoundPlaybackHelper {
    private SoundPlaybackHelper() {
    }

    public static void playFromEntity(
            ServerWorld world,
            Entity entity,
            Identifier soundId,
            SoundCategory category,
            float volume,
            float pitch,
            float rangeBlocks,
            boolean onlyWithServerPack
    ) {
        RegistryEntry<SoundEvent> directEntry = RegistryEntry.of(SoundEvent.of(soundId, rangeBlocks));
        long seed = world.getRandom().nextLong();
        if (!onlyWithServerPack) {
            world.playSoundFromEntity(null, entity, directEntry, category, volume, pitch, seed);
            return;
        }
        PlaySoundFromEntityS2CPacket packet = new PlaySoundFromEntityS2CPacket(directEntry, category, entity, volume, pitch, seed);
        double maxDistSq = Math.pow(Math.max(16.0, rangeBlocks * Math.max(1.0f, volume)), 2.0);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.squaredDistanceTo(entity) <= maxDistSq
                    && PolymerResourcePackUtils.hasMainPack(player)
                    && player.networkHandler != null) {
                player.networkHandler.sendPacket(packet);
            }
        }
    }

    public static void playAtPosition(
            ServerWorld world,
            Vec3d pos,
            Identifier soundId,
            SoundCategory category,
            float volume,
            float pitch,
            float rangeBlocks,
            boolean onlyWithServerPack
    ) {
        RegistryEntry<SoundEvent> directEntry = RegistryEntry.of(SoundEvent.of(soundId, rangeBlocks));
        long seed = world.getRandom().nextLong();
        if (!onlyWithServerPack) {
            world.playSound(null, pos.x, pos.y, pos.z, directEntry, category, volume, pitch, seed);
            return;
        }
        PlaySoundS2CPacket packet = new PlaySoundS2CPacket(directEntry, category, pos.x, pos.y, pos.z, volume, pitch, seed);
        double maxDistSq = Math.pow(Math.max(16.0, rangeBlocks * Math.max(1.0f, volume)), 2.0);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.squaredDistanceTo(pos) <= maxDistSq
                    && PolymerResourcePackUtils.hasMainPack(player)
                    && player.networkHandler != null) {
                player.networkHandler.sendPacket(packet);
            }
        }
    }

    public static void stopSoundNearby(
            ServerWorld world,
            Vec3d center,
            double radiusBlocks,
            @Nullable Identifier soundId,
            @Nullable SoundCategory category
    ) {
        if (soundId == null) {
            return;
        }
        StopSoundS2CPacket packet = new StopSoundS2CPacket(soundId, category);
        double radiusSq = radiusBlocks * radiusBlocks;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.squaredDistanceTo(center) <= radiusSq && player.networkHandler != null) {
                player.networkHandler.sendPacket(packet);
            }
        }
    }

    public static void stopSoundsNearby(
            ServerWorld world,
            Vec3d center,
            double radiusBlocks,
            List<Identifier> soundIds,
            @Nullable SoundCategory category
    ) {
        double radiusSq = radiusBlocks * radiusBlocks;
        List<ServerPlayerEntity> nearby = world.getPlayers(p -> p.squaredDistanceTo(center) <= radiusSq && p.networkHandler != null);
        if (nearby.isEmpty()) {
            return;
        }
        for (Identifier soundId : soundIds) {
            StopSoundS2CPacket packet = new StopSoundS2CPacket(soundId, category);
            for (ServerPlayerEntity player : nearby) {
                player.networkHandler.sendPacket(packet);
            }
        }
    }
}
