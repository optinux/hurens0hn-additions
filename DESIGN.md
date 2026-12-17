# hurens0hn-additions — Server-Side Polymer Mod Design Doc

## Target Platform & Verified Toolchain
- **Minecraft:** `1.21.10` (vanilla clients join with zero client mods; optional server resource pack via `polymer-resource-pack` / `polymer-autohost`)
- **Loader & API:** Fabric Loader `0.17.2`, Fabric API `0.138.4+1.21.10`
- **Mappings:** Yarn `1.21.10+build.3` (matching Polymer's Yarn mappings)
- **Polymer:** `0.14.4+1.21.10` (`eu.pb4:polymer-bundled:0.14.4+1.21.10`)
- **GUI Library:** Patbox `sgui` `1.11.0+1.21.9` (`eu.pb4:sgui:1.11.0+1.21.9`)
- **Build:** Java 21 bytecode target (`options.release = 21`), Gradle `9.9.4`, Fabric Loom `net.fabricmc.fabric-loom-remap` `1.20.2`

---

## 1. Blocks & Items (with Vanilla Fallbacks)

### Blocks
| Block ID | Purpose | Pack Client Look | Packless Vanilla Fallback |
| --- | --- | --- | --- |
| `hurens0hn-additions:weed_crop` | 5-stage crop (`age` 0..4) on `minecraft:farmland`; random ticks, bone meal, right-click harvest, cross-pollination | Empty `BlockModelType.PLANT_BLOCK` + `ItemDisplayElement` showing tinted `weed_crop_stage_0..4` | `minecraft:wheat[age=...]` (mapped 0..7) |
| `hurens0hn-additions:drying_rack` | 4-slot hanging bud dryer with block entity persistence & environmental speed boosts | `minecraft:barrier` (solid hitbox) + `ItemDisplayElement` rack model + 4 upside-down bud displays | `minecraft:scaffolding` |
| `hurens0hn-additions:breeding_table` | Opens the sgui Breeding Table GUI (2 parent seed slots + optional catalyst) | `PolymerBlockResourceUtils.requestBlock(BlockModelType.FULL_BLOCK, ...)` (`breeding_table` cube) | `minecraft:fletching_table` |

### Items
| Item ID | Role | Pack Client Look | Packless Vanilla Fallback |
| --- | --- | --- | --- |
| `hurens0hn-additions:weed_seed` | Plants `weed_crop`; carries `StrainDataComponent` (strain ID, potency/yield/growth traits, generation) | `hurens0hn-additions:weed_seed` (strain-tinted) | `minecraft:wheat_seeds` |
| `hurens0hn-additions:fresh_bud` | Harvested from mature crops; must be hung on a Drying Rack | `hurens0hn-additions:fresh_bud` (strain-tinted) | `minecraft:green_dye` |
| `hurens0hn-additions:dried_bud` | Produced by Drying Rack; ground in Grinder GUI | `hurens0hn-additions:dried_bud` (strain-tinted) | `minecraft:dried_kelp` |
| `hurens0hn-additions:ground_weed` | Output of Grinder; rolled with Rolling Paper or packed into Pipe/Bong | `hurens0hn-additions:ground_weed` (strain-tinted) | `minecraft:sugar` |
| `hurens0hn-additions:rolling_paper` | Crafting ingredient (Paper + Sugar Cane -> 4); also offhand-rolls with ground weed | `hurens0hn-additions:rolling_paper` | `minecraft:paper` |
| `hurens0hn-additions:joint` | Single-use `ConsumableComponent` smokeable carrying strain & traits | `hurens0hn-additions:joint` (strain-tinted tip) | `minecraft:bamboo` |
| `hurens0hn-additions:grinder` | Right-click opens Grinder & Quick-Roll `sgui` menu | `hurens0hn-additions:grinder` | `minecraft:iron_nugget` |
| `hurens0hn-additions:pipe` | Reusable wooden pipe (up to 3 bowls); pack with ground weed in offhand | `hurens0hn-additions:pipe` / `pipe_packed` | `minecraft:stick` |
| `hurens0hn-additions:bong` | Reusable glass bong (up to 5 bowls, +25% effect duration/potency boost, bubble FX) | `hurens0hn-additions:bong` / `bong_packed` | `minecraft:glass_bottle` |
| `hurens0hn-additions:strain_journal` | Opens paginated `sgui` tracking discovered strains, tiers, effects & secret hints | `hurens0hn-additions:strain_journal` | `minecraft:written_book` |
| `hurens0hn-additions:crop_display` | Internal display-only item used inside `ItemDisplayElement`s (`ResourcePackExtras` bridged block models) | `hurens0hn-additions:-/block/<model>` | `minecraft:air` |

*(Plus `BlockItem`s for `drying_rack` -> fallback `minecraft:scaffolding`, and `breeding_table` -> fallback `minecraft:fletching_table`.)*

---

## 2. Data-Driven JSON Formats

### Strain Definition (`data/<ns>/hurens0hn-additions/strains/<id>.json` or `config/hurens0hn-additions/strains/<id>.json`)
```json
{
  "id": "moon_kush",
  "displayName": "Moon Kush",
  "flavorText": "One small puff for Steve, one giant leap off a cliff.",
  "tier": "rare",
  "color": "#9BE7FF",
  "growthTicks": 4800,
  "baseYield": 3,
  "wildDropWeight": 0,
  "particleColor": "#AEEBFF",
  "smokeSound": "minecraft:entity.breeze.inhale",
  "actionbarMessage": "Gravity feels... optional.",
  "effects": [
    { "kind": "attribute", "attribute": "minecraft:gravity", "value": -0.75, "operation": "add_multiplied_base", "durationTicks": 600 },
    { "kind": "attribute", "attribute": "minecraft:jump_strength", "value": 0.90, "operation": "add_multiplied_base", "durationTicks": 600 },
    { "kind": "attribute", "attribute": "minecraft:safe_fall_distance", "value": 24.0, "operation": "add_value", "durationTicks": 600 },
    { "kind": "attribute", "attribute": "minecraft:fall_damage_multiplier", "value": -1.0, "operation": "add_multiplied_base", "durationTicks": 600 },
    { "kind": "mob_effect", "effect": "minecraft:night_vision", "amplifier": 0, "durationTicks": 600 }
  ]
}
```

### Breeding Rule (`data/<ns>/hurens0hn-additions/breeding/<id>.json` or `config/hurens0hn-additions/breeding/<id>.json`)
```json
{
  "parentA": "moon_kush",
  "parentB": "ender_skunk",
  "result": "cosmic_cheesecake",
  "weight": 100,
  "secret": true,
  "requiredCatalyst": "minecraft:ender_pearl",
  "hint": "Cross two out-of-this-world rare strains with an orb from the End."
}
```

### Mod Config (`config/hurens0hn-additions.json`)
```json
{
  "growthSpeedMultiplier": 1.0,
  "dryingTimeTicks": 1200,
  "dryingSunBoostMultiplier": 1.5,
  "effectDurationMultiplier": 1.0,
  "inWorldCrossPollinationChance": 0.25,
  "crossPollinationRadius": 3,
  "breedingMutationChance": 0.12,
  "enableTolerance": true,
  "smokeCooldownTicks": 40,
  "toleranceWindowTicks": 6000,
  "toleranceMaxStacks": 4,
  "grassSeedDropChance": 0.08,
  "requireResourcePack": false
}
```

---

## 3. Effect-Implementation Plan (All 14 Strains, 100% Vanilla-Client Compatible)
All strain effects run purely server-side using vanilla `StatusEffectInstance`, temporary `EntityAttributeModifier`s (with deterministic `hurens0hn-additions:strain_attr/<strain>/<attr>/<idx>` IDs cleaned up on expiry, death, logout, and server stop), particles, sounds, actionbar/title packets, and a batched 5-tick active-player manager:

| Strain | Tier | Implementation |
| --- | --- | --- |
| `ditch_weed` | Common | Mild `nausea` (4s) + `mining_fatigue` (10s) + dry cough villager sound & gray dust |
| `couch_potato` | Common | `slowness` II + `resistance` I + `regeneration` I + `hunger` I (30s) |
| `munchie_mints` | Common | `hunger` II + server-side `munchie_saturation` behavior (detects food level increase and awards +4 hunger / +6.0 saturation with happy burp) |
| `giggle_grass` | Common | `luck` I + `giggle_vibes` behavior (happy villager particles, pitched villager ambient sounds, goofy actionbar quips) |
| `tiny_tim` | Uncommon | `minecraft:scale` `-0.60` (`add_multiplied_base`, ~0.4x size) + `minecraft:step_height` `-0.2` + `speed` I + `jump_boost` I |
| `chicken_dinner` | Uncommon | `slow_falling` I + `chicken_mode` behavior (clucking sound, feather/cloud puffs, periodically drops an egg) |
| `zoomies_diesel` | Uncommon | Phase 1 (0–25s): `speed` II + `haste` II; Phase 2 (`delayTicks: 500`, 15s crash): `slowness` I + `weakness` I + `mining_fatigue` I |
| `creeper_cookies` | Uncommon | `fire_resistance` I + `creeper_prank` behavior (plays `entity.creeper.primed` hiss, waits 30 ticks, spawns harmless `EXPLOSION_EMITTER` particles & explosion sound) |
| `moon_kush` | Rare | `gravity` `-75%` + `jump_strength` `+90%` + `safe_fall_distance` `+24` + `fall_damage_multiplier` `-100%` + `night_vision` |
| `giant_og` | Rare | `minecraft:scale` `+1.0` (`2.0x` size) + `step_height` `+1.0` + `entity_interaction_range` `+2.0` + `block_interaction_range` `+2.0` + `movement_speed` `-25%` + `strength` I |
| `ender_skunk` | Rare | `night_vision` + `ender_blink` behavior (every ~4s teleports player safely 4–8 blocks to a walkable air space with portal particles & sound) |
| `rainbow_runtz` | Rare | `nausea` (8s) + `glowing` + `rainbow_trail` behavior (HSV-cycling `DustParticleEffect` behind moving player + amethyst chimes) |
| `cosmic_cheesecake` | Legendary | Secret hybrid: `slow_falling` + `gravity` `-45%` + `night_vision` + `cosmic_float` behavior (end-rod/totem halo, starry actionbar, periodic gentle lift puff) |
| `void_pickle` | Legendary | Secret hybrid: `speed` II + `invisibility` + `size_wobble` behavior (oscillates `minecraft:scale` between `0.55x` and `1.45x` with squelchy/portal FX) |

---

## 4. Block-Rendering Choice & Justification
- **`WeedCropBlock` & `DryingRackBlock`: `BlockWithElementHolder` + `ItemDisplayElement`** (over a single shared empty/barrier block state)
  - Why: `BlockModelType.PLANT_BLOCK` only has **8 total vanilla sapling states** across *every* Polymer mod on a server (7 usable + 1 reserved for `requestEmpty`), and per-strain × 5 growth stages (`14 × 5 = 70` states, growing infinitely as users add JSON strains!) would immediately exhaust the `PolymerBlockResourceUtils` blockstate pool.
  - With `BlockWithElementHolder`, `WeedCropBlock` uses **only 1** `PolymerBlockResourceUtils.requestEmpty(BlockModelType.PLANT_BLOCK)` state for the entire mod and renders each stage + strain tint color via a lightweight `ItemDisplayElement` referencing `ResourcePackExtras`'s color-tinted bridged block models (`hurens0hn-additions:-/block/weed_crop_stage_0..4`).
  - `BlockBoundAttachment` ties the holder lifecycle directly to chunk load/unload and block placement/removal — zero manual entity tracking leaks.
  - Clients without the resource pack automatically receive `minecraft:wheat[age=...]` (for crops) or `minecraft:scaffolding` (for drying racks) via `getPolymerBlockState(state, context)`!
- **`BreedingTableBlock`: `PolymerTexturedBlock` (`BlockModelType.FULL_BLOCK`)**
  - Uses just **1** full-block state from `PolymerBlockResourceUtils.requestBlock(BlockModelType.FULL_BLOCK, ...)` for an instant solid crafting-style cube with zero display-entity overhead, falling back to `minecraft:fletching_table` for packless clients.
