package dev.hurens0hn.additions.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Immutable item/block component holding strain identity and inherited/mutated plant traits.
 */
public record StrainDataComponent(
        String strainId,
        float potencyTrait,
        float yieldTrait,
        float growthTrait,
        int generation
) {
    public static final StrainDataComponent DEFAULT = new StrainDataComponent("ditch_weed", 1.0f, 1.0f, 1.0f, 0);

    public static final Codec<StrainDataComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("strain_id").forGetter(StrainDataComponent::strainId),
            Codec.FLOAT.optionalFieldOf("potency", 1.0f).forGetter(StrainDataComponent::potencyTrait),
            Codec.FLOAT.optionalFieldOf("yield", 1.0f).forGetter(StrainDataComponent::yieldTrait),
            Codec.FLOAT.optionalFieldOf("growth", 1.0f).forGetter(StrainDataComponent::growthTrait),
            Codec.INT.optionalFieldOf("generation", 0).forGetter(StrainDataComponent::generation)
    ).apply(instance, StrainDataComponent::new));

    public static StrainDataComponent of(String strainId) {
        return new StrainDataComponent(strainId, 1.0f, 1.0f, 1.0f, 0);
    }

    public StrainDataComponent withStrain(String newStrainId) {
        return new StrainDataComponent(newStrainId, potencyTrait, yieldTrait, growthTrait, generation);
    }
}
