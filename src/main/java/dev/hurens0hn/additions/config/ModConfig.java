package dev.hurens0hn.additions.config;

import java.util.ArrayList;
import java.util.List;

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

    public AtzeConfig atze = new AtzeConfig();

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

        if (atze == null) {
            atze = new AtzeConfig();
        }
        atze.sanitize();
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static float clampFloat(float value, float min, float max) {
        if (Float.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static class AtzeConfig {
        public boolean invulnerable = false;
        public boolean dropOnDeath = false;
        public AppearanceConfig appearance = new AppearanceConfig();
        public SpawningConfig spawning = new SpawningConfig();
        public TradingConfig trading = new TradingConfig();
        public ItemsConfig items = new ItemsConfig();
        public VoiceConfig voice = new VoiceConfig();

        public void sanitize() {
            if (appearance == null) appearance = new AppearanceConfig();
            if (spawning == null) spawning = new SpawningConfig();
            if (trading == null) trading = new TradingConfig();
            if (items == null) items = new ItemsConfig();
            if (voice == null) voice = new VoiceConfig();
            appearance.sanitize();
            spawning.sanitize();
            trading.sanitize();
            items.sanitize();
            voice.sanitize();
        }
    }

    public static class AppearanceConfig {
        public boolean showNameTag = true;
        public String displayName = "Atze Schröder";
        public String descriptionSubtitle = "";
        public String skinTextureValue = "";
        public String skinTextureSignature = "";
        public boolean preferSignedSkin = false;
        public boolean holdBruzzler = true;

        public void sanitize() {
            if (displayName == null || displayName.isBlank()) {
                displayName = "Atze Schröder";
            }
            if (descriptionSubtitle == null) {
                descriptionSubtitle = "";
            }
            if (skinTextureValue == null) {
                skinTextureValue = "";
            }
            if (skinTextureSignature == null) {
                skinTextureSignature = "";
            }
        }
    }

    public static class SpawningConfig {
        public boolean enabled = true;
        public boolean respectDoTraderSpawningGameRule = true;
        public int spawnTimerIntervalTicks = 1200;
        public int spawnDelayTicks = 24000;
        public int initialSpawnChancePercent = 25;
        public int spawnChanceStepPercent = 25;
        public int maxSpawnChancePercent = 75;
        public int attemptRollDenominator = 10;
        public int maxConcurrent = 1;
        public int lifetimeTicks = 48000;
        public int minSpawnDistance = 16;
        public int maxSpawnDistance = 48;
        public boolean broadcastArrival = true;

        public void sanitize() {
            spawnTimerIntervalTicks = Math.max(20, spawnTimerIntervalTicks);
            spawnDelayTicks = Math.max(200, spawnDelayTicks);
            initialSpawnChancePercent = Math.max(1, Math.min(100, initialSpawnChancePercent));
            spawnChanceStepPercent = Math.max(0, Math.min(100, spawnChanceStepPercent));
            maxSpawnChancePercent = Math.max(initialSpawnChancePercent, Math.min(100, maxSpawnChancePercent));
            attemptRollDenominator = Math.max(1, Math.min(100, attemptRollDenominator));
            maxConcurrent = Math.max(0, Math.min(16, maxConcurrent));
            lifetimeTicks = Math.max(200, lifetimeTicks);
            minSpawnDistance = Math.max(4, Math.min(96, minSpawnDistance));
            maxSpawnDistance = Math.max(minSpawnDistance + 1, Math.min(128, maxSpawnDistance));
        }
    }

    public static class TradingConfig {
        public String currencyItem = "minecraft:emerald";
        public boolean rewardXp = false;
        public int bruzzlerPrice = 1;
        public int bruzzlerCount = 2;
        public int bruzzlerMaxUses = 16;
        public int redShirtPrice = 8;
        public int redShirtMaxUses = 2;
        public int wigPrice = 12;
        public int wigMaxUses = 2;

        public void sanitize() {
            if (currencyItem == null || currencyItem.isBlank()) {
                currencyItem = "minecraft:emerald";
            }
            bruzzlerPrice = Math.max(1, Math.min(64, bruzzlerPrice));
            bruzzlerCount = Math.max(1, Math.min(64, bruzzlerCount));
            bruzzlerMaxUses = Math.max(1, Math.min(999, bruzzlerMaxUses));
            redShirtPrice = Math.max(1, Math.min(64, redShirtPrice));
            redShirtMaxUses = Math.max(1, Math.min(999, redShirtMaxUses));
            wigPrice = Math.max(1, Math.min(64, wigPrice));
            wigMaxUses = Math.max(1, Math.min(999, wigMaxUses));
        }
    }

    public static class ItemsConfig {
        public int bruzzlerNutrition = 8;
        public float bruzzlerSaturationModifier = 0.8f;
        public boolean bruzzlerAlwaysEdible = false;
        public String bruzzlerEffectId = "";
        public int bruzzlerEffectDurationTicks = 100;
        public int bruzzlerEffectAmplifier = 0;
        public double redShirtArmor = 0.0;
        public double redShirtToughness = 0.0;
        public double wigArmor = 0.0;
        public double wigToughness = 0.0;

        public void sanitize() {
            bruzzlerNutrition = Math.max(1, Math.min(20, bruzzlerNutrition));
            bruzzlerSaturationModifier = clampFloat(bruzzlerSaturationModifier, 0.0f, 5.0f);
            if (bruzzlerEffectId == null) {
                bruzzlerEffectId = "";
            }
            bruzzlerEffectDurationTicks = Math.max(20, bruzzlerEffectDurationTicks);
            bruzzlerEffectAmplifier = Math.max(0, Math.min(10, bruzzlerEffectAmplifier));
            redShirtArmor = clamp(redShirtArmor, 0.0, 30.0);
            redShirtToughness = clamp(redShirtToughness, 0.0, 20.0);
            wigArmor = clamp(wigArmor, 0.0, 30.0);
            wigToughness = clamp(wigToughness, 0.0, 20.0);
        }
    }

    public static class VoiceConfig {
        public boolean enabled = true;
        public boolean onlyPlayWithServerPack = false;
        public int minIntervalTicks = 400;
        public int maxIntervalTicks = 1200;
        public int minGlobalCooldownTicks = 160;
        public int tradeOpenCooldownTicks = 400;
        public double triggerRadiusBlocks = 16.0;
        public float soundRangeBlocks = 24.0f;
        public float volume = 1.0f;
        public String transcriptMode = "floating";
        public int transcriptDurationTicks = 60;
        public List<VoiceLineConfig> lines = defaultLines();

        public void sanitize() {
            minIntervalTicks = Math.max(40, minIntervalTicks);
            maxIntervalTicks = Math.max(minIntervalTicks, maxIntervalTicks);
            minGlobalCooldownTicks = Math.max(20, minGlobalCooldownTicks);
            tradeOpenCooldownTicks = Math.max(0, tradeOpenCooldownTicks);
            triggerRadiusBlocks = clamp(triggerRadiusBlocks, 2.0, 64.0);
            soundRangeBlocks = clampFloat(soundRangeBlocks, 4.0f, 64.0f);
            volume = clampFloat(volume, 0.0f, 2.0f);
            if (transcriptMode == null || (!"floating".equals(transcriptMode) && !"actionbar".equals(transcriptMode) && !"none".equals(transcriptMode))) {
                transcriptMode = "floating";
            }
            transcriptDurationTicks = Math.max(20, Math.min(200, transcriptDurationTicks));
            if (lines == null || lines.isEmpty()) {
                lines = defaultLines();
            } else {
                for (VoiceLineConfig line : lines) {
                    if (line != null) {
                        line.sanitize();
                    }
                }
                lines.removeIf(l -> l == null || l.soundId.isBlank());
                if (lines.isEmpty()) {
                    lines = defaultLines();
                }
            }
        }

        private static List<VoiceLineConfig> defaultLines() {
            List<VoiceLineConfig> defaults = new ArrayList<>();
            defaults.add(new VoiceLineConfig("hurens0hn-additions:entity.atze.voice_1", ""));
            defaults.add(new VoiceLineConfig("hurens0hn-additions:entity.atze.voice_2", ""));
            defaults.add(new VoiceLineConfig("hurens0hn-additions:entity.atze.voice_3", ""));
            return defaults;
        }
    }

    public static class VoiceLineConfig {
        public String soundId = "";
        public String transcript = "";

        public VoiceLineConfig() {
        }

        public VoiceLineConfig(String soundId, String transcript) {
            this.soundId = soundId;
            this.transcript = transcript;
        }

        public void sanitize() {
            if (soundId == null) {
                soundId = "";
            }
            if (transcript == null) {
                transcript = "";
            }
        }
    }
}
