package dev.hurens0hn.additions.config;

/**
 * Configurable gameplay and server-pack settings persisted in config/hurens0hn-additions.json.
 */
public class ModConfig {
    public double growthSpeedMultiplier = 1.0;
    public int dryingTimeTicks = 1200;
    public double dryingSunBoostMultiplier = 1.5;
    public double effectDurationMultiplier = 1.0;
    public double inWorldCrossPollinationChance = 0.25;
    public int crossPollinationRadius = 3;
    public double breedingMutationChance = 0.12;
    public boolean enableTolerance = true;
    public int smokeCooldownTicks = 40;
    public int toleranceWindowTicks = 6000;
    public int toleranceMaxStacks = 4;
    public double grassSeedDropChance = 0.08;
    public boolean requireResourcePack = false;

    public void sanitize() {
        growthSpeedMultiplier = clamp(growthSpeedMultiplier, 0.1, 20.0);
        dryingTimeTicks = Math.max(40, dryingTimeTicks);
        dryingSunBoostMultiplier = clamp(dryingSunBoostMultiplier, 1.0, 5.0);
        effectDurationMultiplier = clamp(effectDurationMultiplier, 0.1, 10.0);
        inWorldCrossPollinationChance = clamp(inWorldCrossPollinationChance, 0.0, 1.0);
        crossPollinationRadius = Math.max(1, Math.min(8, crossPollinationRadius));
        breedingMutationChance = clamp(breedingMutationChance, 0.0, 1.0);
        smokeCooldownTicks = Math.max(0, smokeCooldownTicks);
        toleranceWindowTicks = Math.max(100, toleranceWindowTicks);
        toleranceMaxStacks = Math.max(1, Math.min(20, toleranceMaxStacks));
        grassSeedDropChance = clamp(grassSeedDropChance, 0.0, 1.0);
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
