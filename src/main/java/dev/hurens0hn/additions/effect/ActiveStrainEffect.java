package dev.hurens0hn.additions.effect;

import dev.hurens0hn.additions.data.StrainDefinition;
import dev.hurens0hn.additions.data.StrainEffectEntry;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Runtime state for an active strain instance on a single player.
 */
public final class ActiveStrainEffect {
    public final StrainDefinition strain;
    public final float potencyMultiplier;
    public int elapsedTicks = 0;
    public int maxEndTick = 0;

    public final List<ScheduledEntry> scheduledEntries = new ArrayList<>();
    public final List<AppliedAttribute> activeAttributes = new ArrayList<>();
    public final List<ActiveBehavior> activeBehaviors = new ArrayList<>();

    public ActiveStrainEffect(StrainDefinition strain, float potencyMultiplier) {
        this.strain = strain;
        this.potencyMultiplier = potencyMultiplier;
    }

    public boolean isFinished() {
        return elapsedTicks > maxEndTick
                && scheduledEntries.isEmpty()
                && activeAttributes.isEmpty()
                && activeBehaviors.isEmpty();
    }

    public static final class ScheduledEntry {
        public final int index;
        public final int triggerAtTick;
        public final StrainEffectEntry entry;

        public ScheduledEntry(int index, int triggerAtTick, StrainEffectEntry entry) {
            this.index = index;
            this.triggerAtTick = triggerAtTick;
            this.entry = entry;
        }
    }

    public static final class AppliedAttribute {
        public final RegistryEntry<EntityAttribute> attribute;
        public final Identifier modifierId;
        public int remainingTicks;

        public AppliedAttribute(RegistryEntry<EntityAttribute> attribute, Identifier modifierId, int remainingTicks) {
            this.attribute = attribute;
            this.modifierId = modifierId;
            this.remainingTicks = remainingTicks;
        }
    }

    public static final class ActiveBehavior {
        public final String behaviorId;
        public final int intervalTicks;
        public int remainingTicks;
        public int cooldownTicks;
        public int lastFoodLevel = -1;
        public int pendingDetonateTicks = -1;
        public double wobblePhase = 0.0;
        public float rainbowHue = 0.0f;
        public @Nullable Vec3d lastSafePos = null;
        public @Nullable RegistryKey<World> lastSafeDim = null;

        public ActiveBehavior(String behaviorId, int durationTicks, int intervalTicks) {
            this.behaviorId = behaviorId;
            this.remainingTicks = durationTicks;
            this.intervalTicks = intervalTicks;
            this.cooldownTicks = Math.min(20, intervalTicks);
        }
    }
}
