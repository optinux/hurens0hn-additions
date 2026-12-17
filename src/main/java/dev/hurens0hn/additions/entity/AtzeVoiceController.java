package dev.hurens0hn.additions.entity;

import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.config.ModConfig;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.EntityAttachment;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

/**
 * Handles Atze Schröder's proximity-checked 3D voice playback, non-repeating random selection,
 * global/trade-open cooldowns, and optional floating or actionbar transcript display.
 */
public final class AtzeVoiceController {
    private int ticksSinceLastVoice = 10_000;
    private int ticksSinceTradeVoice = 10_000;
    private int transcriptTicksRemaining = 0;

    @Nullable
    private ElementHolder activeBubbleHolder;

    public void tick(ServerWorld world, AtzeSchroederEntity entity) {
        if (this.ticksSinceLastVoice < 1_000_000) {
            this.ticksSinceLastVoice++;
        }
        if (this.ticksSinceTradeVoice < 1_000_000) {
            this.ticksSinceTradeVoice++;
        }

        if (this.transcriptTicksRemaining > 0) {
            this.transcriptTicksRemaining--;
            if (this.transcriptTicksRemaining == 0) {
                destroyBubble();
            }
        }

        ModConfig.VoiceConfig cfg = ConfigManager.get().atze.voice;
        if (!cfg.enabled || cfg.lines.isEmpty()) {
            return;
        }

        int next = entity.getNextVoiceTick();
        if (next <= 0) {
            entity.setNextVoiceTick(rollInterval(world.getRandom(), cfg));
            if (next < 0) {
                // First initialization on newly spawned entity: wait a full rolled interval before talking
                return;
            }
            if (this.ticksSinceLastVoice < cfg.minGlobalCooldownTicks) {
                return;
            }
            List<ServerPlayerEntity> nearby = findNearbyPlayers(world, entity, cfg.triggerRadiusBlocks);
            if (!nearby.isEmpty()) {
                playRandomLine(world, entity, nearby, cfg);
            }
        } else {
            entity.setNextVoiceTick(next - 1);
        }
    }

    public void onTradeOpen(ServerWorld world, AtzeSchroederEntity entity, ServerPlayerEntity customer) {
        ModConfig.VoiceConfig cfg = ConfigManager.get().atze.voice;
        if (!cfg.enabled || cfg.lines.isEmpty()) {
            return;
        }
        if (this.ticksSinceTradeVoice < cfg.tradeOpenCooldownTicks || this.ticksSinceLastVoice < cfg.minGlobalCooldownTicks) {
            return;
        }
        List<ServerPlayerEntity> nearby = findNearbyPlayers(world, entity, cfg.triggerRadiusBlocks);
        if (nearby.isEmpty()) {
            nearby = List.of(customer);
        }
        playRandomLine(world, entity, nearby, cfg);
        this.ticksSinceTradeVoice = 0;
    }

    private void playRandomLine(
            ServerWorld world,
            AtzeSchroederEntity entity,
            List<ServerPlayerEntity> nearbyPlayers,
            ModConfig.VoiceConfig cfg
    ) {
        int size = cfg.lines.size();
        if (size == 0) {
            return;
        }
        Random random = world.getRandom();
        int idx = random.nextInt(size);
        if (size > 1 && idx == entity.getLastVoiceIndex()) {
            idx = (idx + 1 + random.nextInt(size - 1)) % size;
        }
        entity.setLastVoiceIndex(idx);

        ModConfig.VoiceLineConfig line = cfg.lines.get(idx);
        Identifier soundId = Identifier.tryParse(line.soundId);
        if (soundId == null) {
            return;
        }

        RegistryEntry<SoundEvent> directEntry = RegistryEntry.of(SoundEvent.of(soundId, cfg.soundRangeBlocks));
        long seed = random.nextLong();

        if (!cfg.onlyPlayWithServerPack) {
            world.playSoundFromEntity(null, entity, directEntry, SoundCategory.NEUTRAL, cfg.volume, 1.0f, seed);
        } else {
            PlaySoundFromEntityS2CPacket packet = new PlaySoundFromEntityS2CPacket(
                    directEntry,
                    SoundCategory.NEUTRAL,
                    entity,
                    cfg.volume,
                    1.0f,
                    seed
            );
            double listenDist = Math.max(cfg.triggerRadiusBlocks, cfg.soundRangeBlocks);
            List<ServerPlayerEntity> listeners = findNearbyPlayers(world, entity, listenDist);
            for (ServerPlayerEntity player : listeners) {
                if (PolymerResourcePackUtils.hasMainPack(player) && player.networkHandler != null) {
                    player.networkHandler.sendPacket(packet);
                }
            }
        }

        this.ticksSinceLastVoice = 0;
        showOptionalTranscript(entity, nearbyPlayers, line.transcript, cfg);
    }

    private void showOptionalTranscript(
            AtzeSchroederEntity entity,
            List<ServerPlayerEntity> nearbyPlayers,
            String transcript,
            ModConfig.VoiceConfig cfg
    ) {
        if (transcript == null || transcript.isBlank() || "none".equals(cfg.transcriptMode)) {
            return;
        }
        if ("actionbar".equals(cfg.transcriptMode)) {
            Text msg = Text.literal(transcript);
            for (ServerPlayerEntity player : nearbyPlayers) {
                player.sendMessage(msg, true);
            }
            return;
        }
        // Floating text display bubble above Atze's head
        destroyBubble();
        ElementHolder holder = new ElementHolder();
        TextDisplayElement textElement = new TextDisplayElement(Text.literal(transcript));
        textElement.setTranslation(new Vector3f(0.0f, 2.35f, 0.0f));
        textElement.setBillboardMode(DisplayEntity.BillboardMode.CENTER);
        textElement.setBackground(0xA0000000);
        textElement.setLineWidth(180);
        holder.addElement(textElement);

        EntityAttachment.ofTicking(holder, entity);
        for (ServerPlayerEntity player : nearbyPlayers) {
            if (player.networkHandler != null) {
                holder.startWatching(player.networkHandler);
            }
        }
        this.activeBubbleHolder = holder;
        this.transcriptTicksRemaining = cfg.transcriptDurationTicks;
    }

    public void cleanup() {
        destroyBubble();
        this.transcriptTicksRemaining = 0;
    }

    private void destroyBubble() {
        if (this.activeBubbleHolder != null) {
            this.activeBubbleHolder.destroy();
            this.activeBubbleHolder = null;
        }
    }

    private static List<ServerPlayerEntity> findNearbyPlayers(ServerWorld world, AtzeSchroederEntity entity, double radiusBlocks) {
        double radiusSq = radiusBlocks * radiusBlocks;
        return world.getPlayers(player -> !player.isSpectator() && player.squaredDistanceTo(entity) <= radiusSq);
    }

    private static int rollInterval(Random random, ModConfig.VoiceConfig cfg) {
        int min = cfg.minIntervalTicks;
        int max = Math.max(min, cfg.maxIntervalTicks);
        return min + random.nextInt(max - min + 1);
    }
}
