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
    public MarcellConfig marcell = new MarcellConfig();
    public IntegrationConfig integration = new IntegrationConfig();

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

        if (marcell == null) {
            marcell = new MarcellConfig();
        }
        marcell.sanitize();

        if (integration == null) {
            integration = new IntegrationConfig();
        }
        integration.sanitize();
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
        public int deathExperiencePoints = 10;
        public AppearanceConfig appearance = new AppearanceConfig();
        public SpawningConfig spawning = new SpawningConfig();
        public TradingConfig trading = new TradingConfig();
        public ItemsConfig items = new ItemsConfig();
        public VoiceConfig voice = new VoiceConfig();

        public void sanitize() {
            deathExperiencePoints = Math.max(0, Math.min(1000, deathExperiencePoints));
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
        public int pantsPrice = 10;
        public int pantsMaxUses = 2;
        public int shoesPrice = 6;
        public int shoesMaxUses = 2;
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
            pantsPrice = Math.max(1, Math.min(64, pantsPrice));
            pantsMaxUses = Math.max(1, Math.min(999, pantsMaxUses));
            shoesPrice = Math.max(1, Math.min(64, shoesPrice));
            shoesMaxUses = Math.max(1, Math.min(999, shoesMaxUses));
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
        public double pantsArmor = 0.0;
        public double pantsToughness = 0.0;
        public double shoesArmor = 0.0;
        public double shoesToughness = 0.0;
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
            pantsArmor = clamp(pantsArmor, 0.0, 30.0);
            pantsToughness = clamp(pantsToughness, 0.0, 20.0);
            shoesArmor = clamp(shoesArmor, 0.0, 30.0);
            shoesToughness = clamp(shoesToughness, 0.0, 20.0);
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

    // ------------------------------------------------------------------
    // Marcell D'Avis feature config
    // ------------------------------------------------------------------

    public static class MarcellConfig {
        public boolean enabled = true;
        public MarcellAppearanceConfig appearance = new MarcellAppearanceConfig();
        public MarcellSocketConfig socket = new MarcellSocketConfig();
        public MarcellTimingsConfig timings = new MarcellTimingsConfig();
        public MarcellTradingConfig trading = new MarcellTradingConfig();
        public MarcellCombatConfig combat = new MarcellCombatConfig();
        public MarcellPhoneConfig phone = new MarcellPhoneConfig();
        public MarcellAudioConfig audio = new MarcellAudioConfig();
        public MarcellSafeguardsConfig safeguards = new MarcellSafeguardsConfig();

        public void sanitize() {
            if (appearance == null) appearance = new MarcellAppearanceConfig();
            if (socket == null) socket = new MarcellSocketConfig();
            if (timings == null) timings = new MarcellTimingsConfig();
            if (trading == null) trading = new MarcellTradingConfig();
            if (combat == null) combat = new MarcellCombatConfig();
            if (phone == null) phone = new MarcellPhoneConfig();
            if (audio == null) audio = new MarcellAudioConfig();
            if (safeguards == null) safeguards = new MarcellSafeguardsConfig();
            appearance.sanitize();
            socket.sanitize();
            timings.sanitize();
            trading.sanitize();
            combat.sanitize();
            phone.sanitize();
            audio.sanitize();
            safeguards.sanitize();
        }
    }

    public static class MarcellAppearanceConfig {
        public boolean showNameTag = true;
        public String displayName = "Marcell D'Avis";
        public String descriptionSubtitle = "";
        public String skinTextureValue = "";
        public String skinTextureSignature = "";
        public boolean preferSignedSkin = false;
        public boolean holdPhone = true;

        public void sanitize() {
            if (displayName == null || displayName.isBlank()) {
                displayName = "Marcell D'Avis";
            }
            if (descriptionSubtitle == null) descriptionSubtitle = "";
            if (skinTextureValue == null) skinTextureValue = "";
            if (skinTextureSignature == null) skinTextureSignature = "";
        }
    }

    public static class MarcellSocketConfig {
        public int cooldownTicks = 6000;
        public int doorSearchRadius = 10;
        public boolean allowIronDoors = false;
        public double triggerChance = 0.10;
        public int delayMinTicks = 600;
        public int delayMaxTicks = 2400;

        public void sanitize() {
            cooldownTicks = Math.max(0, cooldownTicks);
            doorSearchRadius = Math.max(2, Math.min(32, doorSearchRadius));
            triggerChance = clamp(triggerChance, 0.0, 1.0);
            delayMinTicks = Math.max(0, delayMinTicks);
            delayMaxTicks = Math.max(delayMinTicks, delayMaxTicks);
        }
    }

    public static class MarcellTimingsConfig {
        public int pollIntervalTicks = 5;
        public int arriveSettleTicks = 10;
        public int pauseAfterHelloTicks = 20;
        public int patienceTicks = 400;
        public int postTradeLingerTicks = 40;
        public int angryMaxDurationTicks = 2400;
        public int kundenMinGapTicks = 40;
        public int kundenMaxGapTicks = 100;

        public void sanitize() {
            pollIntervalTicks = Math.max(1, Math.min(40, pollIntervalTicks));
            arriveSettleTicks = Math.max(1, Math.min(200, arriveSettleTicks));
            pauseAfterHelloTicks = Math.max(0, Math.min(200, pauseAfterHelloTicks));
            patienceTicks = Math.max(40, patienceTicks);
            postTradeLingerTicks = Math.max(1, Math.min(400, postTradeLingerTicks));
            angryMaxDurationTicks = Math.max(100, angryMaxDurationTicks);
            kundenMinGapTicks = Math.max(0, kundenMinGapTicks);
            kundenMaxGapTicks = Math.max(kundenMinGapTicks, kundenMaxGapTicks);
        }
    }

    public static class MarcellTradingConfig {
        public String currencyItem = "minecraft:emerald";
        public int phonePrice = 8;
        public boolean rewardXp = false;
        public boolean disableTradeWhileAngry = true;

        public void sanitize() {
            if (currencyItem == null || currencyItem.isBlank()) {
                currencyItem = "minecraft:emerald";
            }
            phonePrice = Math.max(1, Math.min(64, phonePrice));
        }
    }

    public static class MarcellCombatConfig {
        public double maxHealth = 30.0;
        public double attackDamage = 6.0;
        public int attackCooldownTicks = 20;
        public boolean dropOnDeath = false;
        public int deathExperiencePoints = 10;
        public boolean openDoorsWhenAngry = true;

        public void sanitize() {
            maxHealth = clamp(maxHealth, 1.0, 500.0);
            attackDamage = clamp(attackDamage, 0.5, 40.0);
            attackCooldownTicks = Math.max(5, Math.min(200, attackCooldownTicks));
            deathExperiencePoints = Math.max(0, Math.min(1000, deathExperiencePoints));
        }
    }

    public static class MarcellPhoneConfig {
        public int uses = 1;
        public float itemCooldownSeconds = 5.0f;
        public int targetCooldownTicks = 12000;
        public boolean allowSelfTarget = true;
        public int delayMinTicks = 600;
        public int delayMaxTicks = 2400;
        public int doorSearchRadius = 24;

        public void sanitize() {
            uses = Math.max(1, Math.min(256, uses));
            itemCooldownSeconds = clampFloat(itemCooldownSeconds, 0.0f, 600.0f);
            targetCooldownTicks = Math.max(0, targetCooldownTicks);
            delayMinTicks = Math.max(0, delayMinTicks);
            delayMaxTicks = Math.max(delayMinTicks, delayMaxTicks);
            doorSearchRadius = Math.max(4, Math.min(48, doorSearchRadius));
        }
    }

    public static class MarcellAudioConfig {
        public boolean onlyPlayWithServerPack = false;
        public float dialRangeBlocks = 20.0f;
        public float knockRangeBlocks = 24.0f;
        public float voiceRangeBlocks = 24.0f;
        public float kundenRangeBlocks = 28.0f;
        public float volume = 1.0f;

        public void sanitize() {
            dialRangeBlocks = clampFloat(dialRangeBlocks, 4.0f, 64.0f);
            knockRangeBlocks = clampFloat(knockRangeBlocks, 4.0f, 64.0f);
            voiceRangeBlocks = clampFloat(voiceRangeBlocks, 4.0f, 64.0f);
            kundenRangeBlocks = clampFloat(kundenRangeBlocks, 4.0f, 64.0f);
            volume = clampFloat(volume, 0.0f, 2.0f);
        }
    }

    public static class MarcellSafeguardsConfig {
        public int maxActiveVisitsGlobal = 5;
        public int maxQueuedVisitsGlobal = 15;
        public int maxVisitsPerPlayer = 1;
        public int useMinOpLevel = 0;
        public int adminMinOpLevel = 2;
        public boolean opsBypassByDefault = false;

        public void sanitize() {
            maxActiveVisitsGlobal = Math.max(1, Math.min(64, maxActiveVisitsGlobal));
            maxQueuedVisitsGlobal = Math.max(1, Math.min(128, maxQueuedVisitsGlobal));
            maxVisitsPerPlayer = Math.max(1, Math.min(16, maxVisitsPerPlayer));
            useMinOpLevel = Math.max(0, Math.min(4, useMinOpLevel));
            adminMinOpLevel = Math.max(1, Math.min(4, adminMinOpLevel));
        }
    }

    // ------------------------------------------------------------------
    // Cross-feature Integration config (Weed <-> Atze <-> Marcell)
    // ------------------------------------------------------------------

    public static class IntegrationConfig {
        public boolean enabled = true;
        public boolean allesAtzeEnabled = true;
        public int allesAtzeCooldownTicks = 12000;
        public int allesAtzeBruzzlerCount = 32;
        public double allesAtzeRainRadius = 5.0;
        public boolean bruzzlerMunchiesEnabled = true;
        public boolean atzeBarterEnabled = true;
        public boolean jointNpcInteractionsEnabled = true;
        public int jointDiscountPhonePrice = 4;
        public boolean atzeDisguisePerksEnabled = true;
        public double atzeDisguisePatienceMultiplier = 2.0;
        public int atzeDisguisePhonePrice = 5;
        public boolean grillHotlineEnabled = true;
        public int grillHotlineCooldownTicks = 3600;
        public double grillHotlineWrongNumberChance = 0.20;
        public double dslStrainMarcellChance = 0.20;
        public boolean atzeMarcellEncounterEnabled = true;
        public double deluxeMaxHealth = 50.0;
        public double deluxeMeleeDamage = 9.0;
        public float deluxeProjectileDamage = 5.0f;
        public int deluxeProjectileCooldownTicks = 35;
        public int deluxeBalloonCount = 5;
        public boolean deluxeBalloonsInvulnerable = true;

        public void sanitize() {
            allesAtzeCooldownTicks = Math.max(200, allesAtzeCooldownTicks);
            allesAtzeBruzzlerCount = Math.max(1, Math.min(128, allesAtzeBruzzlerCount));
            allesAtzeRainRadius = clamp(allesAtzeRainRadius, 1.5, 16.0);
            jointDiscountPhonePrice = Math.max(1, Math.min(64, jointDiscountPhonePrice));
            atzeDisguisePatienceMultiplier = clamp(atzeDisguisePatienceMultiplier, 1.0, 10.0);
            atzeDisguisePhonePrice = Math.max(1, Math.min(64, atzeDisguisePhonePrice));
            grillHotlineCooldownTicks = Math.max(0, grillHotlineCooldownTicks);
            grillHotlineWrongNumberChance = clamp(grillHotlineWrongNumberChance, 0.0, 1.0);
            dslStrainMarcellChance = clamp(dslStrainMarcellChance, 0.0, 1.0);
            deluxeMaxHealth = clamp(deluxeMaxHealth, 10.0, 500.0);
            deluxeMeleeDamage = clamp(deluxeMeleeDamage, 1.0, 50.0);
            deluxeProjectileDamage = clampFloat(deluxeProjectileDamage, 0.5f, 40.0f);
            deluxeProjectileCooldownTicks = Math.max(10, Math.min(200, deluxeProjectileCooldownTicks));
            deluxeBalloonCount = Math.max(1, Math.min(12, deluxeBalloonCount));
        }
    }
}
