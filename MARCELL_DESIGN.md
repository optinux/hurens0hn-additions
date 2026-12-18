# Design Document: "Marcell D'Avis" Pushy 1&1 Salesman (`hurens0hn-additions`)

## 1. Visit State Machine (Text Diagram)

### Door Visit Variant (from `"1&1 Telefonanschluss"` block OR `"1&1 Kundenakquise"` near a closed door)
```text
[QUEUED] (delay 30-120s game ticks)
   |  (now >= nextEventTick; target online if phone visit; valid door + outside spot)
   v
[ARRIVING] --- spawn outside door w/ POOF + face door ---> (~10 ticks settle)
   |
   +--> (door opened/broken at any time during ARRIVING..WAITING_AT_DOOR) --------+
   v                                                                               |
[KNOCK_1] (play marcell.knock at door) --(dur(knock))--> [HELLO] (play marcell.hello)
   |                                                                               |
   +--(dur(hello) + pauseAfterHello)--> [KNOCK_2] (play marcell.knock at door)     |
                                            |                                      |
                                            +--(dur(knock))--> [WAITING_AT_DOOR]   |
                                                                 |                 |
                      +--(patienceExpiresTick reached)-----------+                 |
                      |                                          | (door no longer |
                      |                                          v  closed)        |
                      |                                   [DOOR_OPENED] <----------+
                      |                                     (stop prior sound;
                      |                                      play marcell.anruf;
                      |                                      patience = now + dur(anruf) + patience)
                      |                                     |
                      |                                     +--(dur(anruf) elapsed)--> [TRADING_OPEN]
                      |                                                                  |         |
                      |                                   (Merchant trade completed) <---'         | (patience
                      |                                     |                                      |  expired)
                      |                                     v                                      |
                      |                                  [TRADED] (linger 40t -> POOF despawn)     |
                      v                                                                            |
                   [ANGRY] <-----------------------------------------------------------------------+
                     (triggered also immediately if hit/damaged by a player!
                      stop sound, close trade GUI, DoorBlock.setOpen(true) if closed,
                      target = visitTarget or nearest player or attacker,
                      attack cooldown ~30t / dmg 2.0, ANGRY_VILLAGER particles,
                      loop marcell.kunden: next = now + dur(kunden) + rand(2-5s))
                     |
                     +--(Marcell killed OR now >= angryEndsTick (120s))--> [DONE: stop sounds, despawn, release door lock]
```

### Doorless Variant (from `"1&1 Kundenakquise"` when target has no closed door within `doorSearchRadius`)
```text
[QUEUED] --(target offline/opted-out)--> [CANCELLED]
   |
   +--(target online, no closed door within radius)--> spawn 6-8 blocks in front of target
                                                           |
                                                           v
                                                    [DOORLESS_HELLO] (play marcell.hello; face target)
                                                           |
                                                     (dur(hello))
                                                           v
                                                    [DOORLESS_WAIT] (patience starts)
                                                      |           |
       (target approaches <= 4.0 blocks OR right-clicks)         | (patience expired)
                      |                                           v
                      +--> [DOOR_OPENED] -> [TRADING_OPEN] -> [ANGRY]
```

### Shared Exit & Cleanup Invariants
On EVERY terminal transition (completed trade, anger expiry, Marcell death, door broken after anger/cancel, chunk unloaded with no players/invalid spot, target logout on queued/doorless visit, dimension change of target on unspawned/queued/doorless visit, server stop, `/marcell clear`):
1. Send `StopSoundS2CPacket` for all `hurens0hn-additions:marcell.*` sounds (or active clip ID) to nearby players.
2. Reset any active Merchant customer, discard entity (with `POOF` when active), release door lock in `MarcellSavedData`, and remove visit entry.

---

## 2. Explicit Spec Assumptions
1. **Patience Window & `anruf`:** Patience starts at `WAITING_AT_DOOR` (`patienceTicks`, default `400` = 20s). Once the door opens (`DOOR_OPENED`), `anruf` plays (~7.4s) and `patienceExpiresTick` is reset/extended to `(anrufEndTick + patienceTicks)` so players can listen to the full `anruf` clip AND still have the full trade window to click and buy.
2. **Trading During vs After `anruf`:** Per spec ("When it finishes, open the trade menu on right-click"), right-clicking Marcell while `anruf` is still playing shows a polite actionbar message (`"Hang on—listen to the pitch!"`) and opens the Merchant trade UI cleanly once `anruf` finishes (`TRADING_OPEN`), continuing until `patienceExpiresTick` unless traded or interrupted.
3. **Door Broken:** Before `DOOR_OPENED`, breaking the door causes `!DoorBlock.isOpen` check / `!isDoor` check -> treated as opening (`DOOR_OPENED` transition with unlocked air path); during `TRADING_OPEN`, he stays and finishes trading; during `ANGRY`, he keeps chasing without crashing.
4. **Permissions & Safeguards Without `fabric-permissions-api`:** Reflected optional support for `me.lucko.fabric.api.permissions.v0.Permissions` if installed, plus built-in op fallback:
   - `marcell.use`: default `true` for all players (configurable minimum op level, default `0`).
   - `marcell.target.bypass`: explicit permissions check when Fabric Permissions API is present; otherwise `false` unless `/marcell optout` was toggled or `safeguards.opsBypassByDefault` is enabled (so ops can easily test visits on themselves!).
   - `marcell.admin`: op permission level `2`.
5. **Block-Initiated Target:** A socket-initiated visit has `targetUuid = clickingPlayer` if nearby/online at arrival, falling back to nearest non-spectator player within `triggerRadius` if ANGRY (so block visits still finish at their door even if the clicker steps away briefly, whereas phone visits follow a specific target player and cancel if offline).

---

## 3. Block Rendering & Door/"Outside" Detection
- **`TelefonanschlussBlock` (`PolymerBlock` + `BlockWithElementHolder`):**
  - **Choice:** Vanilla `Blocks.stone_button` (client-visible blockstate matching `WallMountedBlock.FACE` (`FLOOR` or `WALL`, forbidding `CEILING`) and `HorizontalFacingBlock.FACING`) paired with `TelefonanschlussElementHolder` (`ItemDisplayElement` showing `hurens0hn-additions:block/telefonanschluss`, scaled & offset flush to floor or wall).
  - **Why:** Exhausts zero `BlockModelType` blockstates from Polymer's limited pool, keeps a slim realistic jack hitbox without blocking corridors, supports all 4 walls + floor rotations cleanly, and falls back seamlessly to a stone button if a client has no resource pack.
- **Door & "Outside" Algorithm (`MarcellDoorFinder`):**
  - Scans `BlockPos.iterate` in radius `doorSearchRadius` (default `10` for socket, `24` for phone) ONLY on interaction / trigger time (never per tick).
  - Filters for `BlockState` where `block instanceof DoorBlock door && !state.get(DoorBlock.OPEN)` and `(cfg.allowIronDoors || door.getBlockSetType().canOpenByHand())`.
  - Normalizes `DoubleBlockHalf.UPPER` down to `LOWER` so upper/lower halves count as one door, deduping by `lowerPos` and choosing the nearest by squared distance.
  - **"Outside" Axis Selection:** Uses `state.get(DoorBlock.FACING)` (the axis perpendicular to a closed door leaf!). Compares candidate positions `doorPos.offset(facing)` vs `doorPos.offset(facing.getOpposite())`: picks the direction **farther** from the phone block (or for doorless-fallbackless phone visits, picks a side with valid standing ground; if both valid when triggered from phone without a reference wall, prefers `facing.getOpposite()` — vanilla door's exterior side — or checks indoor roof openness!). Let's specifically implement: for a reference block (`Telefonanschluss`), pick whichever of `doorAxis+` or `doorAxis-` is strictly farther from `refPos`. Validate `2` blocks of non-colliding air + solid supporting floor below + loaded chunk (`world.isChunkLoaded`). Try small local offsets `(0, +/-1 lateral, 0/+/-1 Y)` if the exact tile has stairs/slabs/carpet. If no safe standing spot exists, cancel visit cleanly.

---

## 4. Persistence Format (`MarcellSavedData`)
- Stored in Overworld `PersistentStateManager` as `"hurens0hn-additions_marcell"` (`PersistentState` + `RecordCodecBuilder` Codec):
  - `visits`: `List<MarcellVisit>` (`visitId`, `state`, `kind` [`SOCKET_DOOR` | `PHONE_DOOR` | `PHONE_DOORLESS`], `dimension` via `World.CODEC`, `doorPos`, `outsidePos`, `socketPos`, `targetUuid`, `requesterUuid`, `entityUuid`, `stateChangedTick`, `nextEventTick`, `patienceExpiresTick`, `angryEndsTick`, `nextKundenTick`, `activeSoundId`).
  - `blockCooldowns`: `Map<GlobalPosKey, Long expiresGameTime>`
  - `targetCooldowns`: `Map<UUID, Long expiresGameTime>`
  - `optedOutPlayers`: `Set<UUID>`
- All timestamps are Overworld `getTime()` game ticks (never wall-clock ms), so chunk/world sleeps pause/resume predictably without drift. On `SERVER_STARTED`, expired queued visits either trigger/prune cleanly, active door visits validate/despawn/resume cleanly, and any orphaned `MarcellDavisEntity` not referenced by a loaded visit is discarded on startup or chunk load.

---

## 5. Entity Approach & Shared Architecture
- Refactors common Mannequin NPC logic into [AbstractMannequinMerchantEntity.java](file:///home/tobias/.t3/projects/hurens0hn-additions/src/main/java/dev/hurens0hn/additions/entity/AbstractMannequinMerchantEntity.java) and [MannequinProfileHelper.java](file:///home/tobias/.t3/projects/hurens0hn-additions/src/main/java/dev/hurens0hn/additions/entity/MannequinProfileHelper.java) so both `AtzeSchroederEntity` and `MarcellDavisEntity` reuse `EntityType.MANNEQUIN`, `DataTracker` collision filtering, skin overrides, signed skin property support, and packless dyed leather fallback cleanly.
- `MarcellDavisEntity` configures `MobNavigation` (`canOpenDoors = true`, `canEnterOpenDoors = true`), passive door-waiting goals, `LongDoorInteractGoal`, custom `MarcellMeleeGoal` (`attackCooldownTicks`, low configurable `ATTACK_DAMAGE = 2.0`), `RevengeGoal` + target-seeking in `ANGRY`, and vanilla `Merchant` UI selling `1x hurens0hn-additions:kundenakquise` for `8` emeralds (`maxUses = 1` per visit).

---

## 6. Audio Build Pipeline & Config Schema
- Shared [scripts/audio_pipeline.py](file:///home/tobias/.t3/projects/hurens0hn-additions/scripts/audio_pipeline.py) used by both `build_atze_audio.py` and [scripts/build_marcell_audio.py](file:///home/tobias/.t3/projects/hurens0hn-additions/scripts/build_marcell_audio.py):
  - Converts each source clip in `assets-src/marcell/audio/` (`dial.mp3`, `knock.mp3`, `hello.mp3`/`hallo.mp3`, `anruf.mp3`, `kunden.mp3`, synthesizing placeholder tones if missing) to mono 32kHz OGG Vorbis with silence trim (`silenceremove`) + EBU R128 normalization (`loudnorm`).
  - Reads exact output duration via `ffprobe` and writes [marcell_audio_manifest.json](file:///home/tobias/.t3/projects/hurens0hn-additions/src/main/resources/assets/hurens0hn-additions/marcell_audio_manifest.json) (`durationMs`, `durationTicks`).
  - Merges non-destructively into [sounds.json](file:///home/tobias/.t3/projects/hurens0hn-additions/src/main/resources/assets/hurens0hn-additions/sounds.json) preserving all `entity.atze.*` keys.
- Runtime playback via shared [SoundPlaybackHelper.java](file:///home/tobias/.t3/projects/hurens0hn-additions/src/main/java/dev/hurens0hn/additions/util/SoundPlaybackHelper.java) using direct unregistered `SoundEvent` holders (`RegistryEntry.of(SoundEvent.of(id, range))`) + `StopSoundS2CPacket`.
- Config lives in `ModConfig.marcell` (`config/hurens0hn-additions.json`): `enabled`, `appearance`, `socket`, `timings`, `trading`, `combat`, `phone`, `audio`, `safeguards`.

---

## 7. Planned New & Modified Files
- **Shared Refactors / Helpers:** `AbstractMannequinMerchantEntity.java`, `MannequinProfileHelper.java`, `SoundPlaybackHelper.java`, `PermissionHelper.java`, `scripts/audio_pipeline.py`, updated `AtzeSchroederEntity.java`, `AtzeProfileHelper.java`, `AtzeVoiceController.java`, `scripts/build_atze_audio.py`.
- **Marcell Feature Files:** `TelefonanschlussBlock.java`, `TelefonanschlussElementHolder.java`, `KundenakquiseItem.java`, `KundenakquiseGui.java`, `MarcellDavisEntity.java`, `MarcellAudioManifest.java`, `MarcellDoorFinder.java`, `MarcellVisit.java`, `MarcellSavedData.java`, `MarcellVisitManager.java`, `scripts/build_marcell_audio.py`, `scripts/generate_marcell_assets.py`.
- **Registries, Data & Assets:** `ModConfig.java`, `AssetPathsRegistry.java`, `ModBlocks.java`, `ModItems.java`, `ModEntities.java`, `ModItemGroups.java`, `ModCommands.java`, `Hurens0hnAdditionsMod.java`, `data/hurens0hn-additions/recipe/telefonanschluss.json`, `data/hurens0hn-additions/loot_table/blocks/telefonanschluss.json`, textures/models/items/sounds/manifest/`en_us.json`/`de_de.json`.
