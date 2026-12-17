# Design Document: "Atze Schröder" Wandering NPC Trader (`hurens0hn-additions`)

## 1. Entity Rendering Approach (`EntityType.MANNEQUIN` via `PolymerEntity`)
### Comparison of Options
| Option | Vanilla Client Look | Animations & Equipment | Networking Overhead | Packless Fallback |
| :--- | :--- | :--- | :--- | :--- |
| **A. `PolymerEntity` -> `EntityType.MANNEQUIN` (Chosen)** | Real player-shaped humanoid (Minecraft 1.21.9+) | Native walking, head tracking, arm swing, held items, armor | Low (native entity spawn + tracked data, no tab-list hacks) | Native Mojang signed texture property (if configured) or visual dyed leather equipment + Bruzzler |
| **B. `polymer-virtual-entity` Fake Player / Displays** | Player model (tab-list `PlayerListS2CPacket` required) or rigid displays | Tab-list add/remove timing hacks; displays lack smooth limb gait | High (custom virtual hierarchy + manual limb animation) | Requires tab-list player entry or mismatched armor stands |
| **C. Villager / Wandering Trader Base** | Long-nosed villager body/robes | Villager animations only (crossed arms, robe) | Low | Looks like a villager, not a player-shaped character |

### Justification & Technical Details
`EntityType.MANNEQUIN` (added in Minecraft 1.21.9, extending `PlayerLikeEntity`) provides a true player-shaped humanoid natively on vanilla clients with full limb animation, held items, and custom skins via `TrackedData<ProfileComponent> PROFILE` — without polluting the player tab list.

- **DataTracker Collision Handling:** `AtzeSchroederEntity` extends `MerchantEntity` (which extends `PassiveEntity` -> `PathAwareEntity` -> `MobEntity` -> `LivingEntity`), so its server-side `DataTracker` registers `MobEntity.MOB_FLAGS` at the same numeric slot as `PlayerLikeEntity.MAIN_ARM_ID`, plus `PassiveEntity.CHILD` and `MerchantEntity.HEAD_ROLLING_TIME_LEFT`. In `PolymerEntity.modifyRawTrackedData`, we strip all tracked entries with `id >= PlayerLikeEntityAccessor.getMainArmId().id()` and inject the client `MannequinEntity` / `PlayerLikeEntity` entries cleanly:
  - `MAIN_ARM_ID`: `Arm.RIGHT`
  - `PLAYER_MODE_CUSTOMIZATION_ID`: `0x7F` (all 7 outer skin layers enabled for afro wig, sunglasses, and polo collar)
  - `PROFILE`: `ProfileComponent` using resource-pack skin `hurens0hn-additions:entity/atze_schroeder` (resolved via `ProfileComponent.CODEC` to a local `ProfileComponent.Static` with `SkinTextures.SkinOverride`), OR optional signed Mojang `GameProfile` (`textures` value + signature) for packless clients when configured.
  - `IMMOVABLE`: `false`
  - `DESCRIPTION`: `Optional.empty()` by default (suppresses vanilla Mannequin's default `"NPC"` subtitle unless configured).
- **Name Tag:** `"Atze Schröder"` via entity custom name + `setCustomNameVisible(...)`, toggled via config.

---

## 2. Wandering AI, Spawning, Despawn & Persistence
- **AI Goals (`initGoals`):** Replicates vanilla `WanderingTraderEntity`:
  - `SwimGoal(0)`
  - `StopFollowingCustomerGoal(1)` (freezes & keeps customer window open cleanly)
  - `FleeEntityGoal(1)` (avoids Zombies, Evokers, Vexes, Vindicators, Pillagers, Illusioners, Zoglins)
  - `EscapeDangerGoal(1)`
  - `LookAtCustomerGoal(1)` (faces trading player)
  - `WanderToTargetGoal(2)` (walks toward spawn/wander target when further than 2 blocks)
  - `GoToWalkTargetGoal(4)` & `WanderAroundFarGoal(8)`
  - `StopAndLookAtEntityGoal(9, PlayerEntity.class, 3.0f, 1.0f)` & `LookAtEntityGoal(10, MobEntity.class, 8.0f)`
- **Spawner (`AtzeSpawnerManager` + `AtzeSpawnerState`):**
  - Attached to `ServerTickEvents.END_WORLD_TICK` for `World.OVERWORLD` only (no per-tick world scans; runs a 1200-tick `spawnTimer` like vanilla `WanderingTraderManager`).
  - Decrements `spawnDelay` (default `24000` ticks) -> ramps `spawnChance` (`25%` -> `+25%` -> max `75%`, resets to `25%` on success) -> checks live count `< config.atze.spawning.maxConcurrent` (default `1`) -> picks a random alive Overworld player -> tries up to 10 random offsets within `[16..48]` blocks in loaded chunks using `Heightmap.Type.WORLD_SURFACE`, `SpawnLocationTypes.ON_GROUND`, `doesNotSuffocateAt`, and `!BiomeTags.WITHOUT_WANDERING_TRADER_SPAWNS`.
  - Sets `despawnDelay` (default `48000` ticks), `wanderTarget`, and optional server arrival broadcast.
- **Persistence (`1.21.10`):**
  - `AtzeSpawnerState` extends `PersistentState` (`PersistentStateType` + `RecordCodecBuilder` Codec) in Overworld `PersistentStateManager` (`spawnTimer`, `spawnDelay`, `spawnChance`).
  - `AtzeSchroederEntity` overrides `writeCustomData(WriteView)` and `readCustomData(ReadView)` calling `super` (persisting `MerchantEntity`'s `Offers` & `uses` via `TradeOfferList.CODEC`), plus `DespawnDelay`, `wander_target`, `LastVoiceIndex`, `NextVoiceTick`, and `SpawnedByManager`.

---

## 3. Vanilla Merchant Trading & Items
- **Merchant UI:** `AtzeSchroederEntity` extends `MerchantEntity`, opening the standard vanilla villager/trader screen (`sendOffers(player, displayName, 1)`) with zero client mods or extra GUI code. No restocking mid-spawn (`canRefreshTrades = false`); fresh stock spawns with a new Atze. `rewardXp` defaults to `false` (configurable).
- **Currency & Default Offers (all configurable in `config/hurens0hn-additions.json`):**
  1. `1x minecraft:emerald` -> `2x hurens0hn-additions:bruzzler` (`maxUses: 16`)
  2. `8x minecraft:emerald` -> `1x hurens0hn-additions:atze_red_shirt` (`maxUses: 2`)
  3. `12x minecraft:emerald` -> `1x hurens0hn-additions:atze_wig` (`maxUses: 2`)

---

## 4. Items & 1.21.10 Equipment Assets
- **`hurens0hn-additions:bruzzler` (`BruzzlerItem`):**
  - Polymer fallback: `Items.COOKED_BEEF`, item model `hurens0hn-additions:bruzzler` (pack) or `null` (packless).
  - Components: `DataComponentTypes.FOOD` (`nutrition: 8`, `saturation: 0.8f`), `DataComponentTypes.CONSUMABLE` (`UseAction.EAT`, `ENTITY_GENERIC_EAT`, optional configurable status effect — `""` / none by default).
- **`hurens0hn-additions:atze_red_shirt` & `hurens0hn-additions:atze_wig` (`AtzeWearableItem`):**
  - Polymer fallbacks: `Items.LEATHER_CHESTPLATE` (red `#C82020`) and `Items.LEATHER_HELMET` (brown `#6B4423`).
  - `DataComponentTypes.EQUIPPABLE`: `EquipmentSlot.CHEST` / `HEAD`, `model(EquipmentAssetKeys.REGISTRY_KEY -> hurens0hn-additions:atze_red_shirt / atze_wig)`.
  - `DataComponentTypes.ATTRIBUTE_MODIFIERS`: `AttributeModifiersComponent.DEFAULT` by default (0 armor/toughness; configurable via unique modifier IDs `hurens0hn-additions:atze_shirt_armor`, etc. to override vanilla leather defaults).
  - Resource pack equipment files:
    - `assets/hurens0hn-additions/equipment/atze_red_shirt.json` & `textures/entity/equipment/humanoid/atze_red_shirt.png` (covers torso + arms).
    - `assets/hurens0hn-additions/equipment/atze_wig.json` & `textures/entity/equipment/humanoid/atze_wig.png` (head + helmet layer).
  - Packless fallback: `modifyBasePolymerItemStack` overrides `EQUIPPABLE` to `EquipmentAssetKeys.LEATHER` and attaches `DYED_COLOR`.
  - **Headwear Limitation:** Vanilla equipment layers render strictly within the cuboid helmet/head box on vanilla clients, so curly afro silhouette detail is achieved via textured alpha edges rather than extra geometry.

---

## 5. Audio Pipeline & Proximity Voice Lines
- **Build Script (`scripts/build_atze_audio.py`):**
  - Scans `assets-src/atze/audio/` for user clips. If empty/missing, synthesizes **3 distinct neutral placeholder tones** via `ffmpeg`.
  - Converts all 3 clips via `ffmpeg` to mono (`-ac 1`), 32kHz, silence-trimmed (`silenceremove`), EBU R128 loudness-normalized (`loudnorm`), OGG Vorbis (`-c:a libvorbis -q:a 2`) at `assets/hurens0hn-additions/sounds/atze/voice_{1,2,3}.ogg`, plus `sounds.json` (`entity.atze.voice_1..3` with `attenuation_distance: 24`).
- **Playback (`AtzeVoiceController`):**
  - Uses direct unregistered `RegistryEntry.of(SoundEvent.of(id, fixedRange))` with `ServerWorld.playSoundFromEntity` (zero registry sync; silent on packless clients without errors).
  - Random interval `400..1200` ticks (20–60 s), global minimum cooldown, trade-open cooldown, non-repeating (`lastClipIndex`), only checks nearby players when timer reaches 0 (no per-tick world scans).
  - Optional `transcript` field per clip (empty `""` by default — nothing invented or attributed; if set by server admin, shows via `TextDisplayElement` floating bubble or actionbar).

---

## 6. Configuration Schema (`ModConfig.atze`)
Nested inside `config/hurens0hn-additions.json`:
- `atze.appearance`: `showNameTag`, `displayName`, `descriptionSubtitle`, `skinTextureValue`, `skinTextureSignature`, `preferSignedSkin`, `holdBruzzler`
- `atze.invulnerable`, `atze.dropOnDeath`
- `atze.spawning`: `enabled`, `respectDoTraderSpawningGameRule`, `spawnDelayTicks`, `spawnTimerIntervalTicks`, `initialSpawnChancePercent`, `spawnChanceStepPercent`, `maxSpawnChancePercent`, `attemptRollDenominator`, `maxConcurrent`, `lifetimeTicks`, `minSpawnDistance`, `maxSpawnDistance`, `broadcastArrival`
- `atze.trading`: `currencyItem`, `rewardXp`, `bruzzlerPrice`, `bruzzlerCount`, `bruzzlerMaxUses`, `redShirtPrice`, `redShirtMaxUses`, `wigPrice`, `wigMaxUses`
- `atze.items`: `bruzzlerNutrition`, `bruzzlerSaturationModifier`, `bruzzlerAlwaysEdible`, `bruzzlerEffectId`, `bruzzlerEffectDurationTicks`, `bruzzlerEffectAmplifier`, `redShirtArmor`, `redShirtToughness`, `wigArmor`, `wigToughness`
- `atze.voice`: `enabled`, `onlyPlayWithServerPack`, `minIntervalTicks`, `maxIntervalTicks`, `minGlobalCooldownTicks`, `tradeOpenCooldownTicks`, `triggerRadiusBlocks`, `soundRangeBlocks`, `volume`, `transcriptMode`, `transcriptDurationTicks`, `lines` (3 entries `{id, transcript}`)

---

## 7. Planned Files
**New:**
- `ATZE_DESIGN.md`
- `src/main/resources/hurens0hn-additions.mixins.json`
- `src/main/java/dev/hurens0hn/additions/mixin/PlayerLikeEntityAccessor.java`
- `src/main/java/dev/hurens0hn/additions/mixin/MannequinEntityAccessor.java`
- `src/main/java/dev/hurens0hn/additions/registry/ModEntities.java`
- `src/main/java/dev/hurens0hn/additions/entity/AtzeProfileHelper.java`
- `src/main/java/dev/hurens0hn/additions/entity/AtzeSchroederEntity.java`
- `src/main/java/dev/hurens0hn/additions/entity/AtzeSpawnerState.java`
- `src/main/java/dev/hurens0hn/additions/entity/AtzeSpawnerManager.java`
- `src/main/java/dev/hurens0hn/additions/entity/AtzeVoiceController.java`
- `src/main/java/dev/hurens0hn/additions/item/BruzzlerItem.java`
- `src/main/java/dev/hurens0hn/additions/item/AtzeWearableItem.java`
- `src/main/resources/assets/hurens0hn-additions/lang/de_de.json`
- `scripts/generate_atze_assets.py` (+ generated skin, item models/textures, equipment JSONs/textures, `assets-src/atze/atze_schroeder_skin_draft.png`)
- `scripts/build_atze_audio.py` (+ generated mono OGGs & `sounds.json`, `assets-src/atze/audio/README.txt`)

**Modified:**
- `src/main/resources/fabric.mod.json`
- `src/main/java/dev/hurens0hn/additions/Hurens0hnAdditionsMod.java`
- `src/main/java/dev/hurens0hn/additions/config/ModConfig.java`
- `src/main/java/dev/hurens0hn/additions/util/AssetPathsRegistry.java`
- `src/main/java/dev/hurens0hn/additions/registry/ModItems.java`
- `src/main/java/dev/hurens0hn/additions/registry/ModItemGroups.java`
- `src/main/java/dev/hurens0hn/additions/registry/ModCommands.java`
- `src/main/resources/assets/hurens0hn-additions/lang/en_us.json`
