# hurens0hn-additions (Server-Side Polymer Mod for Minecraft 1.21.10)

A lighthearted, cartoony, data-driven Fabric mod for Minecraft **1.21.10** built **100% server-side** using **Polymer** and **sgui**. Vanilla Minecraft clients can join with **zero client mods installed** — all custom visuals are delivered optionally via Polymer's generated server resource pack (with automatic vanilla item/block fallbacks for packless clients).

---

## Verified Toolchain & Mappings

| Component | Version |
| --- | --- |
| Minecraft | `1.21.10` |
| Mappings | Yarn `1.21.10+build.3` (same mapping family as Polymer) |
| Fabric Loader | `0.17.2` |
| Fabric API | `0.138.4+1.21.10` |
| Polymer (`polymer-bundled`) | `0.14.4+1.21.10` (bundled via Jar-in-Jar) |
| `sgui` | `1.11.0+1.21.9` (bundled via Jar-in-Jar) |
| Java Target | Java `21` |
| Gradle / Fabric Loom | Gradle `9.9.4` / `net.fabricmc.fabric-loom-remap` `1.20.2` |

---

## Building & Resource Pack Setup

1. Build the server mod JAR:
   ```bash
   ./gradlew clean build
   ```
   The output JAR is generated at `build/libs/hurens0hn-additions-1.0.0.jar` (includes `polymer-bundled` and `sgui` via Jar-in-Jar, so you only need Fabric Loader + Fabric API on your server).

2. Generate / serve the resource pack:
   - **Option A — Polymer AutoHost (Recommended):**
     Enable Polymer AutoHost in `config/polymer/auto-host.json` (`"enabled": true`, choose `"polymer:automatic"` or an external URL/port). Polymer automatically compiles `hurens0hn-additions` assets and prompts joining vanilla clients to download the pack.
   - **Option B — Manual generation:**
     Run `/polymer generate` on the server console to export `polymer/resourcepack.zip`, then host it via `server.properties` (`resource-pack=...`).
   - **Packless fallback:**
     Clients that decline the resource pack still connect and play cleanly — custom crops render as `wheat`, drying racks as `scaffolding`, breeding tables as `fletching_table`, and items display vanilla counterparts (`wheat_seeds`, `green_dye`, `dried_kelp`, `sugar`, `bamboo`, `stick`, `glass_bottle`, `written_book`, etc.).

---

## Replaceable Placeholder Assets

All asset identifiers live in [AssetPathsRegistry.java](src/main/java/dev/hurens0hn/additions/util/AssetPathsRegistry.java), and placeholder pixel art can be regenerated anytime with:
```bash
python3 scripts/generate_assets.py
```

Replace any of these textures under `src/main/resources/assets/hurens0hn-additions/textures/` with your own 16×16 (or higher-res square) PNGs:

### Item Textures
- `assets/hurens0hn-additions/textures/item/weed_seed.png` *(grayscale/white — tinted per strain via `custom_model_data`)*
- `assets/hurens0hn-additions/textures/item/fresh_bud.png` *(grayscale/white — tinted per strain)*
- `assets/hurens0hn-additions/textures/item/dried_bud.png` *(grayscale/white — tinted per strain)*
- `assets/hurens0hn-additions/textures/item/ground_weed.png` *(grayscale/white — tinted per strain)*
- `assets/hurens0hn-additions/textures/item/rolling_paper.png`
- `assets/hurens0hn-additions/textures/item/joint_body.png` *(untinted paper/filter layer)*
- `assets/hurens0hn-additions/textures/item/joint_tip.png` *(grayscale/white — tinted per strain)*
- `assets/hurens0hn-additions/textures/item/grinder.png`
- `assets/hurens0hn-additions/textures/item/pipe.png`
- `assets/hurens0hn-additions/textures/item/pipe_packed.png`
- `assets/hurens0hn-additions/textures/item/bong.png`
- `assets/hurens0hn-additions/textures/item/bong_packed.png`
- `assets/hurens0hn-additions/textures/item/strain_journal.png`

### Block & Icon Textures
- `assets/hurens0hn-additions/textures/block/weed_crop_stage_0.png` .. `weed_crop_stage_4.png` *(grayscale/white — tinted per strain)*
- `assets/hurens0hn-additions/textures/block/drying_rack_wood.png`
- `assets/hurens0hn-additions/textures/block/breeding_table_top.png`
- `assets/hurens0hn-additions/textures/block/breeding_table_side.png`
- `assets/hurens0hn-additions/textures/block/breeding_table_bottom.png`
- `assets/hurens0hn-additions/icon.png`

---

## Configuration & Data-Driven Extensions (Zero Java Changes)

### Config File: `config/hurens0hn-additions.json`
Generated automatically on startup with defaults:
- `growthSpeedMultiplier` (`1.0`), `dryingTimeTicks` (`1200`), `dryingSunBoostMultiplier` (`1.5`), `effectDurationMultiplier` (`1.0`)
- `inWorldCrossPollinationChance` (`0.25`), `crossPollinationRadius` (`3`), `breedingMutationChance` (`0.12`)
- `enableTolerance` (`true`), `smokeCooldownTicks` (`40`), `toleranceWindowTicks` (`6000`), `toleranceMaxStacks` (`4`)
- `grassSeedDropChance` (`0.08`), `requireResourcePack` (`false`)

### Adding Custom Strains
Drop a JSON file into `config/hurens0hn-additions/strains/<id>.json` (or a datapack `data/<ns>/hurens0hn-additions/strains/<id>.json`) and run `/weed reload`:
```json
{
  "id": "super_melon",
  "displayName": "Super Melon",
  "flavorText": "Tastes like summer picnics.",
  "tier": "uncommon",
  "color": "#FF6B8B",
  "growthTicks": 2800,
  "baseYield": 3,
  "wildDropWeight": 5,
  "particleColor": "#FFA6BA",
  "smokeSound": "minecraft:entity.breeze.inhale",
  "actionbarMessage": "Refreshing!",
  "effects": [
    { "kind": "mob_effect", "effect": "minecraft:regeneration", "amplifier": 0, "durationTicks": 300 },
    { "kind": "attribute", "attribute": "minecraft:jump_strength", "value": 0.4, "operation": "add_multiplied_base", "durationTicks": 400 }
  ]
}
```
Supported `kind` values: `"mob_effect"`, `"attribute"`, `"behavior"` (`creeper_prank`, `chicken_mode`, `ender_blink`, `rainbow_trail`, `munchie_saturation`, `giggle_vibes`, `size_wobble`, `cosmic_float`).

### Adding Custom Breeding Combos
Drop a JSON file into `config/hurens0hn-additions/breeding/<name>.json` (or `data/<ns>/hurens0hn-additions/breeding/<name>.json`):
```json
{
  "parentA": "ditch_weed",
  "parentB": "rainbow_runtz",
  "result": "super_melon",
  "weight": 100,
  "secret": false,
  "requiredCatalyst": "",
  "hint": "Cross Ditch Weed with Rainbow Runtz."
}
```

---

## Operator Commands (`/weed`, permission level 2+)
- `/weed give <player> <item> [strain] [count]` — give any hurens0hn-additions item or strain-specific seed/bud/ground/joint
- `/weed strains` — list all loaded strains grouped by tier
- `/weed reload` — reload `config/hurens0hn-additions.json`, custom strain/breeding overrides, and datapacks
- `/weed clear [player]` — remove all active hurens0hn-additions effects, temporary attributes, and tolerance
- `/weed unlock <player> <strain|all>` — unlock entries in a player's Strain Journal

---

## Step-by-Step Test Checklist
1. **Get Seeds:** Break short/tall grass or ferns (`8%` drop rate), buy from a Wandering Trader, or run `/weed give @s weed_seed moon_kush 4`.
2. **Grow:** Till dirt with a hoe to create farmland, right-click the top of farmland with Herb Seeds, and wait or apply Bone Meal through stages `0 -> 4`. Right-click at stage `4` to harvest Fresh Buds + seeds (and unlock the strain in your Strain Journal).
3. **Dry:** Craft a Drying Rack (`3 planks + 3 sticks + 1 string`), place it, and right-click with Fresh Buds (up to 4 slots hang upside down). Wait ~60s (faster in open sunlight; slower in rain), then right-click to collect Dried Buds.
4. **Grind & Roll:** Craft a Herb Grinder (`4 iron nuggets + 4 iron ingots + 1 flint`) and Rolling Papers (`paper + sugar cane` -> 4). Right-click the Grinder to open its `sgui` menu, grind Dried Buds -> 2× Ground Herb, and roll with Rolling Paper -> Joint (or roll in a vanilla crafting table or via offhand quick-roll).
5. **Smoke:** Hold Right-Click with a Joint (`1.8s`), or craft a Pipe/Bong, hold Ground Herb in your offhand to pack (`3` hits / `5` hits with `+25%` boost), and hold Right-Click to smoke! Test `/weed clear` or death/relog to verify attribute cleanup (scale, gravity, jump strength, reach).
6. **Crossbreed & Journal:** Craft a Breeding Table (`crafting_table + flower_pot + bone_meal + planks`), place 2 parent seeds + optional catalyst (`minecraft:ender_pearl` for `moon_kush` + `ender_skunk` -> `cosmic_cheesecake`), click Crossbreed, and inspect your Strain Journal (`book + fern + emerald`). Also plant two different strains within 3 blocks and harvest mature crops to test in-world cross-pollination.

---

## Known Limitations (Vanilla-Client Server-Side Constraints)
- **No custom client shaders/FOV distortion or custom HUD bars:** Vanilla clients cannot render custom post-processing shaders (e.g. kaleidoscopic screen warping) or custom status effect icons; visuals rely on vanilla status effects (`nausea`, `night_vision`, `glowing`), vanilla attributes (`scale`, `gravity`, `jump_strength`, etc.), particles, sounds, and actionbar/title text.
- **Resource-pack opt-out:** Vanilla players who decline the server resource pack see vanilla fallback blocks/items (`wheat`, `scaffolding`, `fletching_table`, `bamboo`, `green_dye`) instead of custom pixel-art textures, though all mechanics, GUIs, and effects work identically.
- **Recipe book:** Custom `hurens0hn-additions:joint_rolling` uses a server-side `SpecialCraftingRecipe` (`PolymerObject`), so it crafts normally in a 2×2/3×3 crafting grid and Grinder GUI, but won't auto-preview in the vanilla client's green recipe book.
- **No live Minecraft server instance in this container:** Compilation, remapping, JAR bundling, and JSON syntax were verified here, while live multi-player gameplay was not executed in a headless server during build.
