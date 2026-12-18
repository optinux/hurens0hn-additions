package dev.hurens0hn.additions.integration;

import dev.hurens0hn.additions.Hurens0hnAdditionsMod;
import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainManager;
import dev.hurens0hn.additions.util.AssetPathsRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.awt.Color;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies temporary visual, attribute, and behavior reactions from smoked/infused strains
 * onto NPC entities (Atze Schröder and Marcell D'Avis) and cleans modifiers up cleanly.
 */
public final class NpcStrainEffectHelper {
    private static final String MODIFIER_PREFIX = "npc_strain/";
    private static final Map<UUID, ActiveNpcStrain> ACTIVE = new ConcurrentHashMap<>();

    private NpcStrainEffectHelper() {
    }

    public static void applyStrainToNpc(ServerWorld world, LivingEntity npc, @Nullable String strainId, int durationTicks) {
        if (npc == null || !npc.isAlive() || strainId == null || strainId.isBlank()) {
            return;
        }
        String normalized = strainId.trim().toLowerCase(Locale.ROOT);
        StrainDefinition def = StrainManager.get(normalized);
        clearEntity(npc);

        int clampedDuration = Math.max(40, durationTicks);
        ActiveNpcStrain state = new ActiveNpcStrain(world.getRegistryKey(), normalized, def.particleRgbColor(), clampedDuration);

        switch (normalized) {
            case "tiny_tim" -> {
                addTempAttr(npc, state, EntityAttributes.SCALE, "scale", -0.55, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
                addTempAttr(npc, state, EntityAttributes.MOVEMENT_SPEED, "speed", 0.25, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            }
            case "giant_og" -> {
                addTempAttr(npc, state, EntityAttributes.SCALE, "scale", 0.85, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
                addTempAttr(npc, state, EntityAttributes.STEP_HEIGHT, "step", 0.5, EntityAttributeModifier.Operation.ADD_VALUE);
                addTempAttr(npc, state, EntityAttributes.MOVEMENT_SPEED, "speed", -0.20, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            }
            case "moon_kush", "cosmic_cheesecake" -> {
                addTempAttr(npc, state, EntityAttributes.GRAVITY, "gravity", -0.70, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
                addTempAttr(npc, state, EntityAttributes.SAFE_FALL_DISTANCE, "safe_fall", 20.0, EntityAttributeModifier.Operation.ADD_VALUE);
            }
            case "void_pickle" -> {
                addTempAttr(npc, state, EntityAttributes.MOVEMENT_SPEED, "speed", 0.25, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
                npc.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, clampedDuration, 0, false, true, false));
            }
            case "zoomies_diesel" -> {
                addTempAttr(npc, state, EntityAttributes.MOVEMENT_SPEED, "speed", 0.45, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            }
            case "dsl_16000_haze" -> {
                addTempAttr(npc, state, EntityAttributes.MOVEMENT_SPEED, "speed", 0.35, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            }
            case "rainbow_runtz" -> {
                npc.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, clampedDuration, 0, false, false, false));
            }
            case "chicken_dinner" -> {
                npc.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, clampedDuration, 0, false, true, false));
            }
            case "grillmeister_og" -> {
                npc.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, clampedDuration, 0, false, true, false));
            }
            case "couch_potato" -> {
                addTempAttr(npc, state, EntityAttributes.MOVEMENT_SPEED, "speed", -0.35, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE);
                npc.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, clampedDuration, 0, false, true, false));
            }
            default -> {
                // Visual dust aura handled in tickNpcStrains
            }
        }

        ACTIVE.put(npc.getUuid(), state);
        world.spawnParticles(
                new DustParticleEffect(def.particleRgbColor(), 1.35f),
                npc.getX(), npc.getY() + 1.1, npc.getZ(),
                12, 0.25, 0.35, 0.25, 0.02
        );
    }

    public static void tick(MinecraftServer server, int step) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, ActiveNpcStrain>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveNpcStrain> entry = it.next();
            ActiveNpcStrain active = entry.getValue();
            ServerWorld world = server.getWorld(active.dimension);
            if (world == null) {
                it.remove();
                continue;
            }
            Entity raw = world.getEntity(entry.getKey());
            if (!(raw instanceof LivingEntity npc) || !npc.isAlive()) {
                it.remove();
                continue;
            }

            active.elapsedTicks += step;
            active.remainingTicks -= step;
            if (active.remainingTicks <= 0) {
                removeAppliedModifiers(npc, active);
                it.remove();
                continue;
            }

            tickBehavior(world, npc, active, step);
        }
    }

    private static void tickBehavior(ServerWorld world, LivingEntity npc, ActiveNpcStrain active, int step) {
        Random rand = world.getRandom();
        switch (active.strainId) {
            case "rainbow_runtz" -> {
                active.rainbowHue = (active.rainbowHue + 0.09f) % 1.0f;
                int rgb = Color.HSBtoRGB(active.rainbowHue, 0.9f, 1.0f) & 0xFFFFFF;
                world.spawnParticles(new DustParticleEffect(rgb, 1.4f), npc.getX(), npc.getY() + 0.8, npc.getZ(), 4, 0.25, 0.4, 0.25, 0.0);
                if (active.elapsedTicks % 60 == 0) {
                    world.playSound(null, npc.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.NEUTRAL, 0.5f, 1.1f);
                }
            }
            case "void_pickle" -> {
                active.phase += 0.45;
                double offset = Math.sin(active.phase) * 0.42;
                EntityAttributeInstance scale = npc.getAttributeInstance(EntityAttributes.SCALE);
                if (scale != null) {
                    Identifier id = AssetPathsRegistry.id(MODIFIER_PREFIX + "wobble");
                    scale.removeModifier(id);
                    scale.addTemporaryModifier(new EntityAttributeModifier(id, offset, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                }
            }
            case "creeper_cookies" -> {
                if (active.pendingExplosionTicks > 0) {
                    active.pendingExplosionTicks -= step;
                    if (active.pendingExplosionTicks <= 0) {
                        active.pendingExplosionTicks = -1;
                        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, npc.getX(), npc.getY() + 0.8, npc.getZ(), 1, 0, 0, 0, 0);
                        world.playSound(null, npc.getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.NEUTRAL, 0.85f, 1.05f);
                    }
                } else if (active.elapsedTicks % 90 == 0 && rand.nextBoolean()) {
                    world.playSound(null, npc.getBlockPos(), SoundEvents.ENTITY_CREEPER_PRIMED, SoundCategory.NEUTRAL, 0.95f, 1.0f);
                    active.pendingExplosionTicks = 30;
                }
            }
            case "chicken_dinner" -> {
                if (active.elapsedTicks % 75 == 0) {
                    world.playSound(null, npc.getBlockPos(), SoundEvents.ENTITY_CHICKEN_AMBIENT, SoundCategory.NEUTRAL, 0.8f, 1.0f);
                    if (rand.nextInt(3) == 0) {
                        ItemEntity egg = new ItemEntity(EntityType.ITEM, world);
                        egg.setStack(new ItemStack(Items.EGG));
                        egg.setPosition(npc.getX(), npc.getY() + 0.2, npc.getZ());
                        world.spawnEntity(egg);
                    }
                }
            }
            case "zoomies_diesel", "dsl_16000_haze" -> {
                if (!active.crashed && active.elapsedTicks >= active.totalTicks / 2) {
                    active.crashed = true;
                    removeAppliedModifiers(npc, active);
                    npc.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, Math.max(40, active.remainingTicks), 1, false, true, false));
                    world.spawnParticles(ParticleTypes.SMOKE, npc.getX(), npc.getY() + 1.0, npc.getZ(), 8, 0.25, 0.3, 0.25, 0.02);
                    if ("dsl_16000_haze".equals(active.strainId)) {
                        world.playSound(null, npc.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.NEUTRAL, 0.7f, 0.65f);
                    }
                } else if (!active.crashed && "dsl_16000_haze".equals(active.strainId)) {
                    world.spawnParticles(new DustParticleEffect(0x2E6BFF, 1.25f), npc.getX(), npc.getY() + 0.7, npc.getZ(), 3, 0.2, 0.3, 0.2, 0.0);
                }
            }
            case "grillmeister_og" -> {
                if (active.elapsedTicks % 15 == 0) {
                    world.spawnParticles(ParticleTypes.FLAME, npc.getX(), npc.getY() + 1.0, npc.getZ(), 3, 0.25, 0.3, 0.25, 0.01);
                    world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, npc.getX(), npc.getY() + 1.4, npc.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
                }
            }
            default -> {
                if (active.elapsedTicks % 20 == 0) {
                    world.spawnParticles(
                            new DustParticleEffect(active.particleColor, 1.15f),
                            npc.getX(), npc.getY() + 1.1, npc.getZ(),
                            3, 0.25, 0.3, 0.25, 0.0
                    );
                }
            }
        }
    }

    private static void addTempAttr(
            LivingEntity npc,
            ActiveNpcStrain state,
            RegistryEntry<EntityAttribute> attr,
            String key,
            double value,
            EntityAttributeModifier.Operation op
    ) {
        EntityAttributeInstance instance = npc.getAttributeInstance(attr);
        if (instance == null) {
            return;
        }
        Identifier id = AssetPathsRegistry.id(MODIFIER_PREFIX + key);
        instance.removeModifier(id);
        instance.addTemporaryModifier(new EntityAttributeModifier(id, value, op));
        state.modifiers.add(new AppliedMod(attr, id));
    }

    private static void removeAppliedModifiers(LivingEntity npc, ActiveNpcStrain state) {
        for (AppliedMod mod : state.modifiers) {
            EntityAttributeInstance inst = npc.getAttributeInstance(mod.attr);
            if (inst != null) {
                inst.removeModifier(mod.id);
            }
        }
        state.modifiers.clear();
        EntityAttributeInstance scale = npc.getAttributeInstance(EntityAttributes.SCALE);
        if (scale != null) {
            scale.removeModifier(AssetPathsRegistry.id(MODIFIER_PREFIX + "wobble"));
        }
    }

    public static void clearEntity(LivingEntity npc) {
        if (npc == null) {
            return;
        }
        ActiveNpcStrain prev = ACTIVE.remove(npc.getUuid());
        if (prev != null) {
            removeAppliedModifiers(npc, prev);
        }
        for (RegistryEntry<EntityAttribute> attr : Registries.ATTRIBUTE.getIndexedEntries()) {
            EntityAttributeInstance inst = npc.getAttributeInstance(attr);
            if (inst == null) {
                continue;
            }
            List<Identifier> ids = new ArrayList<>();
            for (EntityAttributeModifier mod : inst.getModifiers()) {
                if (Hurens0hnAdditionsMod.MOD_ID.equals(mod.id().getNamespace()) && mod.id().getPath().startsWith(MODIFIER_PREFIX)) {
                    ids.add(mod.id());
                }
            }
            for (Identifier id : ids) {
                inst.removeModifier(id);
            }
        }
    }

    public static void clearAll() {
        ACTIVE.clear();
    }

    private record AppliedMod(RegistryEntry<EntityAttribute> attr, Identifier id) {
    }

    private static final class ActiveNpcStrain {
        final net.minecraft.registry.RegistryKey<net.minecraft.world.World> dimension;
        final String strainId;
        final int particleColor;
        final int totalTicks;
        int remainingTicks;
        int elapsedTicks = 0;
        double phase = 0.0;
        float rainbowHue = 0.0f;
        boolean crashed = false;
        int pendingExplosionTicks = -1;
        final List<AppliedMod> modifiers = new ArrayList<>();

        ActiveNpcStrain(
                net.minecraft.registry.RegistryKey<net.minecraft.world.World> dimension,
                String strainId,
                int particleColor,
                int durationTicks
        ) {
            this.dimension = dimension;
            this.strainId = strainId;
            this.particleColor = particleColor;
            this.totalTicks = durationTicks;
            this.remainingTicks = durationTicks;
        }
    }
}
