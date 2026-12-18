package dev.hurens0hn.additions.effect;

import dev.hurens0hn.additions.Hurens0hnAdditionsMod;
import dev.hurens0hn.additions.config.ConfigManager;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainEffectEntry;
import dev.hurens0hn.additions.entity.AtzeSchroederEntity;
import dev.hurens0hn.additions.integration.IntegrationSavedData;
import dev.hurens0hn.additions.marcell.MarcellSavedData;
import dev.hurens0hn.additions.marcell.MarcellVisitManager;
import dev.hurens0hn.additions.registry.ModEntities;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.HungerManager;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.awt.Color;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies and ticks all vanilla-compatible strain effects (mob effects, temporary attributes,
 * particles, sounds, and custom server-side behaviors) with strict multiplayer cleanup.
 */
public final class StrainEffectManager {
    private static final String ATTR_PREFIX = "strain_attr/";
    private static final int TICK_INTERVAL = 5;
    private static final List<String> GIGGLE_QUIPS = List.of(
            "Hehe... square clouds.",
            "Why are villager noses so aerodynamic?",
            "Everything is cubes. Always has been.",
            "Wait... did that cow just wink at you?",
            "Diamond? No, shiny blue rock."
    );

    private static final Map<UUID, List<ActiveStrainEffect>> ACTIVE = new ConcurrentHashMap<>();
    private static long tickCounter = 0;

    private StrainEffectManager() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(StrainEffectManager::onServerTick);

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayerEntity player) {
                clearPlayer(player);
                ToleranceManager.clear(player.getUuid());
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                clearPlayer(handler.player)
        );

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                sweepStaleModifiers(handler.player)
        );

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                clearPlayer(player);
            }
            ACTIVE.clear();
            ToleranceManager.clearAll();
        });
    }

    public static boolean tryApplySmoke(ServerPlayerEntity player, StrainDefinition strain, float potencyTrait, float methodBoost, boolean waterBong) {
        MinecraftServer server = player.getEntityWorld().getServer();
        long nowTick = server != null ? server.getTicks() : tickCounter;

        long cooldownLeft = ToleranceManager.getRemainingCooldownTicks(player.getUuid(), nowTick);
        if (cooldownLeft > 0) {
            player.sendMessage(
                    Text.literal("Easy there! Catch your breath for " + String.format(Locale.ROOT, "%.1fs", cooldownLeft / 20.0))
                            .formatted(Formatting.GRAY),
                    true
            );
            return false;
        }

        float toleranceMult = ToleranceManager.recordSmokeAndGetMultiplier(player.getUuid(), nowTick);
        float combinedMult = (float) (ConfigManager.get().effectDurationMultiplier * Math.max(0.5f, potencyTrait) * methodBoost * toleranceMult);

        spawnSmokeBurst(player, strain, waterBong);
        applyStrainEffects(player, strain, combinedMult);
        return true;
    }

    private static void spawnSmokeBurst(ServerPlayerEntity player, StrainDefinition strain, boolean waterBong) {
        ServerWorld world = player.getEntityWorld();
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        Vec3d puffPos = eye.add(look.multiply(0.55));

        world.spawnParticles(
                new DustParticleEffect(strain.particleRgbColor(), 1.35f),
                puffPos.x, puffPos.y, puffPos.z,
                14, 0.22, 0.18, 0.22, 0.02
        );
        world.spawnParticles(
                ParticleTypes.CAMPFIRE_COSY_SMOKE,
                puffPos.x, puffPos.y + 0.05, puffPos.z,
                6, 0.12, 0.12, 0.12, 0.015
        );

        if (waterBong) {
            world.spawnParticles(
                    ParticleTypes.BUBBLE_POP,
                    puffPos.x, puffPos.y - 0.15, puffPos.z,
                    10, 0.18, 0.12, 0.18, 0.04
            );
            world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_BUBBLE_COLUMN_BUBBLE_POP, SoundCategory.PLAYERS, 0.9f, 1.15f);
            world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_SPLASH, SoundCategory.PLAYERS, 0.35f, 1.3f);
        }

        SoundEvent smokeSound = SoundEvents.ENTITY_BREEZE_INHALE;
        Identifier soundId = Identifier.tryParse(strain.smokeSound);
        if (soundId != null) {
            smokeSound = Registries.SOUND_EVENT.getOptionalValue(soundId).orElse(SoundEvents.ENTITY_BREEZE_INHALE);
        }
        world.playSound(null, player.getBlockPos(), smokeSound, SoundCategory.PLAYERS, 0.8f, 1.0f);
    }

    public static void applyStrainEffects(ServerPlayerEntity player, StrainDefinition strain, float durationScale) {
        List<ActiveStrainEffect> list = ACTIVE.computeIfAbsent(player.getUuid(), ignored -> new ArrayList<>());
        // Remove any previous instance of the exact same strain so modifiers reset cleanly
        Iterator<ActiveStrainEffect> existingIt = list.iterator();
        while (existingIt.hasNext()) {
            ActiveStrainEffect existing = existingIt.next();
            if (existing.strain.id.equals(strain.id)) {
                cleanupInstance(player, existing);
                existingIt.remove();
            }
        }

        ActiveStrainEffect active = new ActiveStrainEffect(strain, durationScale);
        int maxEnd = 0;

        for (int i = 0; i < strain.effects.size(); i++) {
            StrainEffectEntry entry = strain.effects.get(i);
            int delay = entry.safeDelayTicks();
            int duration = Math.max(20, Math.round(entry.safeDurationTicks() * durationScale));
            maxEnd = Math.max(maxEnd, delay + duration);

            if (delay == 0) {
                activateEntry(player, active, i, entry, duration);
            } else {
                active.scheduledEntries.add(new ActiveStrainEffect.ScheduledEntry(i, delay, entry));
            }
        }
        active.maxEndTick = maxEnd;
        list.add(active);

        if (!strain.actionbarMessage.isBlank()) {
            player.sendMessage(
                    Text.literal(strain.actionbarMessage).styled(s -> s.withColor(strain.rgbColor())),
                    true
            );
        }
        if (!strain.titleMessage.isBlank()) {
            player.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 45, 15));
            player.networkHandler.sendPacket(new TitleS2CPacket(
                    Text.literal(strain.titleMessage).styled(s -> s.withColor(strain.rgbColor()).withBold(true))
            ));
            player.networkHandler.sendPacket(new SubtitleS2CPacket(
                    Text.literal(strain.flavorText).formatted(Formatting.GRAY, Formatting.ITALIC)
            ));
        }

        MinecraftServer server = player.getEntityWorld().getServer();
        if (server != null && ConfigManager.get().integration.enabled) {
            if ("grillmeister_og".equals(strain.id)) {
                long now = MarcellSavedData.gameTime(server);
                IntegrationSavedData.get(server).activateGrillBeacon(player.getUuid(), now + 6000L);
            } else if ("dsl_16000_haze".equals(strain.id)) {
                double chance = ConfigManager.get().integration.dslStrainMarcellChance;
                if (chance > 0.0 && player.getEntityWorld().getRandom().nextDouble() < chance) {
                    if (MarcellVisitManager.tryQueueAmbientVisit(server, player)) {
                        player.sendMessage(Text.translatableWithFallback(
                                "message.hurens0hn-additions.integration.dsl_signal_lost",
                                "DSL sync dropped! Someone at 1&1 just noticed..."
                        ).formatted(Formatting.AQUA), true);
                    }
                }
            }
        }
    }

    public static boolean hasActiveEffect(UUID playerId) {
        List<ActiveStrainEffect> list = ACTIVE.get(playerId);
        return list != null && !list.isEmpty();
    }

    public static boolean hasActiveStrain(UUID playerId, String strainId) {
        List<ActiveStrainEffect> list = ACTIVE.get(playerId);
        if (list == null || strainId == null) {
            return false;
        }
        for (ActiveStrainEffect inst : list) {
            if (strainId.equals(inst.strain.id)) {
                return true;
            }
        }
        return false;
    }

    private static void activateEntry(ServerPlayerEntity player, ActiveStrainEffect active, int index, StrainEffectEntry entry, int duration) {
        if (entry.message != null && !entry.message.isBlank()) {
            player.sendMessage(Text.literal(entry.message).formatted(Formatting.YELLOW), true);
        }
        switch (entry.normalizedKind()) {
            case "mob_effect" -> applyMobEffect(player, entry, duration);
            case "attribute" -> applyAttributeModifier(player, active, index, entry, duration);
            case "behavior" -> {
                ActiveStrainEffect.ActiveBehavior behavior = new ActiveStrainEffect.ActiveBehavior(
                        entry.behavior, duration, entry.safeIntervalTicks()
                );
                if ("munchie_saturation".equals(behavior.behaviorId) || "grillmeister_aura".equals(behavior.behaviorId)) {
                    behavior.lastFoodLevel = player.getHungerManager().getFoodLevel();
                }
                if ("dsl_lag_spike".equals(behavior.behaviorId)) {
                    behavior.lastSafePos = player.getEntityPos();
                    behavior.lastSafeDim = player.getEntityWorld().getRegistryKey();
                }
                active.activeBehaviors.add(behavior);
            }
            default -> Hurens0hnAdditionsMod.LOGGER.warn("Unknown strain effect kind '{}' in strain '{}'", entry.kind, active.strain.id);
        }
    }

    private static void applyMobEffect(ServerPlayerEntity player, StrainEffectEntry entry, int duration) {
        Identifier effectId = Identifier.tryParse(entry.effect);
        if (effectId == null) {
            return;
        }
        Optional<RegistryEntry.Reference<StatusEffect>> opt = Registries.STATUS_EFFECT.getEntry(effectId);
        if (opt.isEmpty()) {
            Hurens0hnAdditionsMod.LOGGER.warn("Unknown status effect '{}' in strain config", entry.effect);
            return;
        }
        player.addStatusEffect(new StatusEffectInstance(
                opt.get(),
                duration,
                Math.max(0, entry.amplifier),
                false,
                true,
                true
        ));
    }

    private static void applyAttributeModifier(ServerPlayerEntity player, ActiveStrainEffect active, int index, StrainEffectEntry entry, int duration) {
        Optional<RegistryEntry.Reference<EntityAttribute>> opt = resolveAttribute(entry.attribute);
        if (opt.isEmpty()) {
            Hurens0hnAdditionsMod.LOGGER.warn("Unknown attribute '{}' in strain '{}'", entry.attribute, active.strain.id);
            return;
        }
        RegistryEntry<EntityAttribute> attrEntry = opt.get();
        EntityAttributeInstance instance = player.getAttributeInstance(attrEntry);
        if (instance == null) {
            return;
        }

        String safeAttrName = attrEntry.getIdAsString().replace(':', '_').replace('.', '_');
        Identifier modId = AssetPathsRegistry.id(ATTR_PREFIX + active.strain.id + "/" + safeAttrName + "/" + index);
        EntityAttributeModifier.Operation op = parseOperation(entry.operation);

        instance.removeModifier(modId);
        instance.addTemporaryModifier(new EntityAttributeModifier(modId, entry.value, op));
        active.activeAttributes.add(new ActiveStrainEffect.AppliedAttribute(attrEntry, modId, duration));
    }

    private static Optional<RegistryEntry.Reference<EntityAttribute>> resolveAttribute(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        Identifier id = Identifier.tryParse(raw.trim());
        if (id == null) {
            return Optional.empty();
        }
        Optional<RegistryEntry.Reference<EntityAttribute>> direct = Registries.ATTRIBUTE.getEntry(id);
        if (direct.isPresent()) {
            return direct;
        }
        String path = id.getPath();
        if (path.startsWith("generic.")) {
            return Registries.ATTRIBUTE.getEntry(Identifier.of(id.getNamespace(), path.substring("generic.".length())));
        }
        if (path.startsWith("player.")) {
            return Registries.ATTRIBUTE.getEntry(Identifier.of(id.getNamespace(), path.substring("player.".length())));
        }
        return Optional.empty();
    }

    private static EntityAttributeModifier.Operation parseOperation(String op) {
        if (op == null) {
            return EntityAttributeModifier.Operation.ADD_VALUE;
        }
        return switch (op.trim().toLowerCase(Locale.ROOT)) {
            case "add_multiplied_base", "multiply_base" -> EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case "add_multiplied_total", "multiply_total" -> EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            default -> EntityAttributeModifier.Operation.ADD_VALUE;
        };
    }

    private static void onServerTick(MinecraftServer server) {
        tickCounter++;
        if (tickCounter % TICK_INTERVAL != 0 || ACTIVE.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<UUID, List<ActiveStrainEffect>>> playerIt = ACTIVE.entrySet().iterator();
        while (playerIt.hasNext()) {
            Map.Entry<UUID, List<ActiveStrainEffect>> mapEntry = playerIt.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(mapEntry.getKey());
            if (player == null || player.isDisconnected()) {
                playerIt.remove();
                continue;
            }
            if (!player.isAlive()) {
                clearList(player, mapEntry.getValue());
                playerIt.remove();
                continue;
            }

            List<ActiveStrainEffect> list = mapEntry.getValue();
            Iterator<ActiveStrainEffect> instIt = list.iterator();
            while (instIt.hasNext()) {
                ActiveStrainEffect active = instIt.next();
                tickInstance(player, active, TICK_INTERVAL);
                if (active.isFinished()) {
                    cleanupInstance(player, active);
                    instIt.remove();
                }
            }
            if (list.isEmpty()) {
                playerIt.remove();
            }
        }
    }

    private static void tickInstance(ServerPlayerEntity player, ActiveStrainEffect active, int step) {
        active.elapsedTicks += step;

        // 1. Trigger delayed entries
        Iterator<ActiveStrainEffect.ScheduledEntry> schedIt = active.scheduledEntries.iterator();
        while (schedIt.hasNext()) {
            ActiveStrainEffect.ScheduledEntry sched = schedIt.next();
            if (active.elapsedTicks >= sched.triggerAtTick) {
                int duration = Math.max(20, Math.round(sched.entry.safeDurationTicks() * active.potencyMultiplier));
                activateEntry(player, active, sched.index, sched.entry, duration);
                schedIt.remove();
            }
        }

        // 2. Count down temporary attributes
        Iterator<ActiveStrainEffect.AppliedAttribute> attrIt = active.activeAttributes.iterator();
        while (attrIt.hasNext()) {
            ActiveStrainEffect.AppliedAttribute attr = attrIt.next();
            attr.remainingTicks -= step;
            if (attr.remainingTicks <= 0) {
                EntityAttributeInstance instance = player.getAttributeInstance(attr.attribute);
                if (instance != null) {
                    instance.removeModifier(attr.modifierId);
                }
                attrIt.remove();
            }
        }

        // 3. Tick custom behaviors
        Iterator<ActiveStrainEffect.ActiveBehavior> behIt = active.activeBehaviors.iterator();
        while (behIt.hasNext()) {
            ActiveStrainEffect.ActiveBehavior beh = behIt.next();
            beh.remainingTicks -= step;
            if (beh.remainingTicks <= 0) {
                cleanupBehavior(player, beh);
                behIt.remove();
                continue;
            }
            tickBehavior(player, active, beh, step);
        }
    }

    private static void tickBehavior(ServerPlayerEntity player, ActiveStrainEffect active, ActiveStrainEffect.ActiveBehavior beh, int step) {
        ServerWorld world = player.getEntityWorld();
        Random rand = world.getRandom();

        switch (beh.behaviorId) {
            case "munchie_saturation" -> {
                HungerManager hm = player.getHungerManager();
                int current = hm.getFoodLevel();
                if (beh.lastFoodLevel >= 0 && current > beh.lastFoodLevel) {
                    hm.add(4, 0.75f);
                    world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 0.7f, 1.1f);
                    player.sendMessage(Text.literal("Munchies satisfied! +Bonus Saturation").formatted(Formatting.AQUA), true);
                }
                beh.lastFoodLevel = hm.getFoodLevel();
            }
            case "rainbow_trail" -> {
                beh.rainbowHue = (beh.rainbowHue + 0.08f) % 1.0f;
                int rgb = Color.HSBtoRGB(beh.rainbowHue, 0.9f, 1.0f) & 0xFFFFFF;
                Vec3d vel = player.getVelocity();
                if (vel.horizontalLengthSquared() > 0.002 || rand.nextInt(3) == 0) {
                    world.spawnParticles(
                            new DustParticleEffect(rgb, 1.4f),
                            player.getX(), player.getY() + 0.45, player.getZ(),
                            3, 0.25, 0.2, 0.25, 0.0
                    );
                }
                if (active.elapsedTicks % 60 == 0) {
                    world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.4f, 0.8f + rand.nextFloat() * 0.6f);
                }
            }
            case "size_wobble" -> {
                beh.wobblePhase += 0.45;
                double offset = Math.sin(beh.wobblePhase) * 0.45;
                EntityAttributeInstance scale = player.getAttributeInstance(EntityAttributes.SCALE);
                if (scale != null) {
                    Identifier wobbleId = wobbleModifierId();
                    scale.removeModifier(wobbleId);
                    scale.addTemporaryModifier(new EntityAttributeModifier(wobbleId, offset, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                }
                if (active.elapsedTicks % 25 == 0) {
                    world.spawnParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 0.8, player.getZ(), 4, 0.3, 0.4, 0.3, 0.02);
                }
            }
            case "creeper_prank" -> {
                if (beh.pendingDetonateTicks > 0) {
                    beh.pendingDetonateTicks -= step;
                    if (beh.pendingDetonateTicks <= 0) {
                        beh.pendingDetonateTicks = -1;
                        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 0.6, player.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
                        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.PLAYERS, 0.9f, 1.0f);
                    }
                    return;
                }
                beh.cooldownTicks -= step;
                if (beh.cooldownTicks <= 0) {
                    beh.cooldownTicks = beh.intervalTicks + rand.nextInt(40);
                    world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_CREEPER_PRIMED, SoundCategory.PLAYERS, 1.0f, 1.0f);
                    beh.pendingDetonateTicks = 30;
                }
            }
            case "chicken_mode" -> {
                beh.cooldownTicks -= step;
                if (beh.cooldownTicks <= 0) {
                    beh.cooldownTicks = beh.intervalTicks + rand.nextInt(40);
                    world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_CHICKEN_AMBIENT, SoundCategory.PLAYERS, 0.9f, 0.9f + rand.nextFloat() * 0.25f);
                    world.spawnParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.4, player.getZ(), 5, 0.25, 0.15, 0.25, 0.02);
                    if (rand.nextInt(3) == 0) {
                        ItemEntity egg = new ItemEntity(EntityType.ITEM, world);
                        egg.setStack(new ItemStack(Items.EGG));
                        egg.setPosition(player.getX(), player.getY() + 0.2, player.getZ());
                        world.spawnEntity(egg);
                        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_CHICKEN_EGG, SoundCategory.PLAYERS, 0.8f, 1.0f);
                    }
                }
            }
            case "ender_blink" -> {
                beh.cooldownTicks -= step;
                if (beh.cooldownTicks <= 0) {
                    beh.cooldownTicks = beh.intervalTicks + rand.nextInt(35);
                    tryShortBlink(player, world, rand);
                }
            }
            case "giggle_vibes" -> {
                beh.cooldownTicks -= step;
                if (beh.cooldownTicks <= 0) {
                    beh.cooldownTicks = beh.intervalTicks + rand.nextInt(40);
                    world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.5, player.getZ(), 6, 0.4, 0.3, 0.4, 0.02);
                    world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_VILLAGER_CELEBRATE, SoundCategory.PLAYERS, 0.7f, 1.35f + rand.nextFloat() * 0.3f);
                    String quip = GIGGLE_QUIPS.get(rand.nextInt(GIGGLE_QUIPS.size()));
                    player.sendMessage(Text.literal(quip).formatted(Formatting.GREEN), true);
                }
            }
            case "cosmic_float" -> {
                beh.cooldownTicks -= step;
                if (beh.cooldownTicks <= 0) {
                    beh.cooldownTicks = beh.intervalTicks;
                    world.spawnParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.1, player.getZ(), 5, 0.45, 0.45, 0.45, 0.02);
                    if (rand.nextInt(4) == 0) {
                        world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0, player.getZ(), 6, 0.35, 0.35, 0.35, 0.08);
                    }
                }
            }
            case "grillmeister_aura" -> {
                HungerManager hm = player.getHungerManager();
                int currentFood = hm.getFoodLevel();
                if (beh.lastFoodLevel >= 0 && currentFood > beh.lastFoodLevel) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 0, false, true, true));
                    world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_CAMPFIRE_CRACKLE, SoundCategory.PLAYERS, 0.8f, 1.15f);
                }
                beh.lastFoodLevel = hm.getFoodLevel();

                beh.cooldownTicks -= step;
                if (beh.cooldownTicks <= 0) {
                    beh.cooldownTicks = beh.intervalTicks;
                    world.spawnParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.9, player.getZ(), 4, 0.35, 0.35, 0.35, 0.01);
                    world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, player.getX(), player.getY() + 1.3, player.getZ(), 2, 0.2, 0.2, 0.2, 0.015);
                    if (active.elapsedTicks % 80 == 0) {
                        for (AtzeSchroederEntity atze : world.getEntitiesByType(ModEntities.ATZE_SCHROEDER, LivingEntity::isAlive)) {
                            if (atze.squaredDistanceTo(player) <= 48.0 * 48.0) {
                                atze.setWanderTarget(player.getBlockPos());
                                atze.setPositionTarget(player.getBlockPos(), 16);
                            }
                        }
                    }
                }
            }
            case "dsl_bandwidth" -> {
                Vec3d vel = player.getVelocity();
                if (vel.horizontalLengthSquared() > 0.002 || rand.nextInt(3) == 0) {
                    int color = rand.nextBoolean() ? 0x2E6BFF : 0x7EC8FF;
                    world.spawnParticles(
                            new DustParticleEffect(color, 1.3f),
                            player.getX(), player.getY() + 0.5, player.getZ(),
                            3, 0.22, 0.2, 0.22, 0.0
                    );
                }
                if (active.elapsedTicks % 50 == 0) {
                    world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.PLAYERS, 0.35f, 1.35f);
                }
            }
            case "dsl_lag_spike" -> {
                if (beh.lastSafeDim != world.getRegistryKey() || beh.lastSafePos == null) {
                    beh.lastSafeDim = world.getRegistryKey();
                    beh.lastSafePos = player.getEntityPos();
                }
                beh.cooldownTicks -= step;
                if (beh.cooldownTicks <= 0) {
                    beh.cooldownTicks = beh.intervalTicks + rand.nextInt(25);
                    Vec3d target = beh.lastSafePos;
                    double distSq = player.squaredDistanceTo(target.x, target.y, target.z);
                    if (!player.hasVehicle() && distSq >= 2.25 && distSq <= 36.0 && isSafePosition(world, target)) {
                        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(), 10, 0.25, 0.4, 0.25, 0.05);
                        player.teleport(world, target.x, target.y, target.z, Set.of(), player.getYaw(), player.getPitch(), false);
                        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.PLAYERS, 0.6f, 0.65f);
                        player.sendMessage(Text.translatableWithFallback(
                                "message.hurens0hn-additions.integration.dsl_packet_loss",
                                "Packet loss! Re-syncing 1&1 DSL..."
                        ).formatted(Formatting.AQUA), true);
                    }
                    beh.lastSafePos = player.getEntityPos();
                } else if (active.elapsedTicks % 20 == 0 && player.isOnGround()) {
                    beh.lastSafePos = player.getEntityPos();
                }
            }
            default -> {
            }
        }
    }

    private static boolean isSafePosition(ServerWorld world, Vec3d pos) {
        BlockPos feet = BlockPos.ofFloored(pos);
        BlockPos head = feet.up();
        BlockPos floor = feet.down();
        return world.isInBuildLimit(feet)
                && world.isChunkLoaded(feet)
                && !world.getBlockState(floor).getCollisionShape(world, floor).isEmpty()
                && world.getBlockState(feet).getCollisionShape(world, feet).isEmpty()
                && world.getBlockState(head).getCollisionShape(world, head).isEmpty()
                && world.getFluidState(feet).isEmpty()
                && world.getFluidState(head).isEmpty();
    }

    private static void tryShortBlink(ServerPlayerEntity player, ServerWorld world, Random rand) {
        if (player.hasVehicle()) {
            return;
        }
        for (int attempt = 0; attempt < 8; attempt++) {
            double dx = (rand.nextDouble() - 0.5) * 12.0;
            double dz = (rand.nextDouble() - 0.5) * 12.0;
            if (dx * dx + dz * dz < 9.0) {
                continue;
            }
            int tx = MathHelper.floor(player.getX() + dx);
            int tz = MathHelper.floor(player.getZ() + dz);
            int baseY = MathHelper.floor(player.getY());

            for (int dy = 2; dy >= -3; dy--) {
                BlockPos feet = new BlockPos(tx, baseY + dy, tz);
                BlockPos head = feet.up();
                BlockPos floor = feet.down();
                BlockState floorState = world.getBlockState(floor);
                if (!world.isInBuildLimit(feet) || !world.isChunkLoaded(feet)) {
                    continue;
                }
                if (!floorState.getCollisionShape(world, floor).isEmpty()
                        && world.getBlockState(feet).getCollisionShape(world, feet).isEmpty()
                        && world.getBlockState(head).getCollisionShape(world, head).isEmpty()
                        && world.getFluidState(feet).isEmpty()) {
                    world.spawnParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 0.9, player.getZ(), 14, 0.3, 0.5, 0.3, 0.1);
                    world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 0.7f, 1.1f);
                    player.teleport(world, tx + 0.5, feet.getY(), tz + 0.5, Set.of(), player.getYaw(), player.getPitch(), false);
                    world.spawnParticles(ParticleTypes.PORTAL, tx + 0.5, feet.getY() + 0.9, tz + 0.5, 16, 0.3, 0.5, 0.3, 0.1);
                    world.playSound(null, feet, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 0.8f, 1.0f);
                    return;
                }
            }
        }
    }

    private static void cleanupBehavior(ServerPlayerEntity player, ActiveStrainEffect.ActiveBehavior beh) {
        if ("size_wobble".equals(beh.behaviorId)) {
            EntityAttributeInstance scale = player.getAttributeInstance(EntityAttributes.SCALE);
            if (scale != null) {
                scale.removeModifier(wobbleModifierId());
            }
        }
    }

    private static void cleanupInstance(ServerPlayerEntity player, ActiveStrainEffect active) {
        for (ActiveStrainEffect.AppliedAttribute attr : active.activeAttributes) {
            EntityAttributeInstance instance = player.getAttributeInstance(attr.attribute);
            if (instance != null) {
                instance.removeModifier(attr.modifierId);
            }
        }
        active.activeAttributes.clear();
        for (ActiveStrainEffect.ActiveBehavior beh : active.activeBehaviors) {
            cleanupBehavior(player, beh);
        }
        active.activeBehaviors.clear();
        active.scheduledEntries.clear();
    }

    private static void clearList(ServerPlayerEntity player, List<ActiveStrainEffect> list) {
        for (ActiveStrainEffect inst : list) {
            cleanupInstance(player, inst);
        }
        list.clear();
    }

    public static void clearPlayer(ServerPlayerEntity player) {
        List<ActiveStrainEffect> list = ACTIVE.remove(player.getUuid());
        if (list != null) {
            clearList(player, list);
        }
        sweepStaleModifiers(player);
    }

    public static void sweepStaleModifiers(ServerPlayerEntity player) {
        for (EntityAttributeInstance instance : player.getAttributes().getAttributesToSend()) {
            removeModModifiers(instance);
        }
        for (RegistryEntry<EntityAttribute> attr : Registries.ATTRIBUTE.getIndexedEntries()) {
            EntityAttributeInstance instance = player.getAttributeInstance(attr);
            if (instance != null) {
                removeModModifiers(instance);
            }
        }
    }

    private static void removeModModifiers(EntityAttributeInstance instance) {
        List<Identifier> toRemove = new ArrayList<>();
        for (EntityAttributeModifier mod : instance.getModifiers()) {
            Identifier id = mod.id();
            if (Hurens0hnAdditionsMod.MOD_ID.equals(id.getNamespace()) && id.getPath().startsWith(ATTR_PREFIX)) {
                toRemove.add(id);
            }
        }
        for (Identifier id : toRemove) {
            instance.removeModifier(id);
        }
    }

    private static Identifier wobbleModifierId() {
        return AssetPathsRegistry.id(ATTR_PREFIX + "void_pickle/wobble");
    }
}
