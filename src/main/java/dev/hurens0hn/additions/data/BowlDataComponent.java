package dev.hurens0hn.additions.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Server-side data component tracking packed charges and strain inside reusable pipes and bongs.
 */
public record BowlDataComponent(
        String strainId,
        int charges,
        float potencyTrait
) {
    public static final Codec<BowlDataComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("strain_id").forGetter(BowlDataComponent::strainId),
            Codec.INT.fieldOf("charges").forGetter(BowlDataComponent::charges),
            Codec.FLOAT.optionalFieldOf("potency", 1.0f).forGetter(BowlDataComponent::potencyTrait)
    ).apply(instance, BowlDataComponent::new));

    public BowlDataComponent consumeCharge() {
        return new BowlDataComponent(strainId, Math.max(0, charges - 1), potencyTrait);
    }
}
