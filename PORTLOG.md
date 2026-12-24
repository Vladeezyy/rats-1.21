# Port log: Rats 8.1.3 (Forge 1.20.1) → NeoForge + Fabric 1.21.1, then 26.x

Source: `AlexModGuy/Rats`, branch `1.20` (last commit fcf30564, 2024-11-15, "add fishing indicator to fisherman rats"),
mod version 8.1.3, LGPL-3.0. 644 Java files, ~57k lines, 159 files use Forge API.

Dependency: Citadel (model boxes, animations). Citadel has no Fabric build and no 26.x build, so the classes Rats
uses (`AdvancedEntityModel`, `AdvancedModelBox`, `BasicModelPart`, `ModelAnimator`, `Animation`, `AnimationHandler`,
`IAnimatedEntity`) live in our library **Rampart** (`Vladeezyy/rampart`, NeoForge + Fabric, package
`dev.vladeezyy.rampart`). Rampart sends the animation packet only to the players tracking the entity (Citadel: to
every player of the server) and renders model boxes without per-vertex allocations. `PacketBufferUtils.readTag/writeTag`
→ vanilla `FriendlyByteBuf.readNbt/writeNbt`.

## Plan

1. NeoForge 1.21.1 first (the code in `neoforge/`), mechanical converters from the Ice and Fire port in `tools/port/`
   (`port_java.py`: imports, registries, `ResourceLocation`, Citadel → Rampart; `convert_resources.py`: 1.21 data
   folders, recipe/loot/advancement format, `forge:` → `c:` tags).
2. Then hand porting: registries (`DeferredHolder`), capabilities → data attachments, network → payloads, item NBT →
   data components, enum extensions (`MobCategory`, `Rarity`, raider type) → NeoForge enum extender, loot modifiers
   (codecs), Ratlantis built-in datapack, structures, rendering API.
3. Split: vanilla code to `common/`, NeoForge-only parts behind `Platform`, then the Fabric module.
4. Tests (self-test, client scene, net test, stress with FPS/MSPT vs vanilla), fixes of the original's bugs.
5. 26.1.2 / 26.2 / 26.3 as branches `mc/<version>` (Rampart first).

## Bugs of the original to fix in the port

Open issues of `AlexModGuy/Rats` (72 open, 2026-10-19), the ones about 1.19–1.20 behaviour:

| Issue | Problem | Status in the port |
|---|---|---|
| [#838](https://github.com/AlexModGuy/Rats/issues/838) (17 comments) | Tamed rat stuck holding cheese, does nothing | Fixed: taming no longer copies the cheese into the hand; a working rat drops food it may not eat (test) |
| [#818](https://github.com/AlexModGuy/Rats/issues/818), [#844](https://github.com/AlexModGuy/Rats/issues/844) | Lumberjack rat stops working; breaks only near trees, picks up one item | Fixed: unreachable trees skipped for a minute; paths cover the whole radius-staff area (they ended at the follow range, 12 blocks) (test). One item per trip without the Platter is the upgrade's design |
| [#887](https://github.com/AlexModGuy/Rats/issues/887), [#920](https://github.com/AlexModGuy/Rats/issues/920), [#902](https://github.com/AlexModGuy/Rats/issues/902) | Rats stop interacting with chests/crops after a while; planter does nothing | Fixed: pickup/deposit give up on a chest they cannot reach and retry later; the farmer plants any seed on dry farmland (test) |
| [#850](https://github.com/AlexModGuy/Rats/issues/850), [#945](https://github.com/AlexModGuy/Rats/issues/945) | Rats stop working when the owner is offline / world opened to LAN | Fixed: vanilla's sit goal sat every pet with an offline owner; the rats' own sit goal only sits on command (test) |
| [#907](https://github.com/AlexModGuy/Rats/issues/907) | Rat tubes do nothing | Fixed (broken since 1.14): tamed rats path through tube networks (any tube, only through open or joined sides, up and down shafts), climb shafts, and get the 1.12 tube inside (10 px; the 8 px of the model caught a 0.49 rat on the edges) (tests: a sealed room behind a tube, a room 3 blocks up a shaft) |
| [#871](https://github.com/AlexModGuy/Rats/issues/871) | Ethereal transport rat does not phase through blocks | Fixed: noPhysics and no gravity back (lost in 1.19), straight paths (test) |
| [#787](https://github.com/AlexModGuy/Rats/issues/787) | Patrol paths cleared on restart | Fixed: the loaded path is a new list, so it is synced (test) |
| [#827](https://github.com/AlexModGuy/Rats/issues/827) | Crash `NoSuchElementException` while ticking (Plague Doctor) | Fixed: purifying liquid / Dutchrat sword damage sources take the owner (null-safe) |
| [#913](https://github.com/AlexModGuy/Rats/issues/913) | Crash when taming | Log expired (mclo.gs 404); taming by thrown and creative cheese tested, no crash |
| [#885](https://github.com/AlexModGuy/Rats/issues/885) | `StackOverflowError` with plague beast / mounts (1.16) | 1.16 code; mounts and bosses tested for 10 s without errors |
| [#822](https://github.com/AlexModGuy/Rats/issues/822) | Bee-upgrade rat on Follow Me does not attack the owner's target | Fixed: a flying rat in the air had no path, so its melee goal never started (test) |
| [#848](https://github.com/AlexModGuy/Rats/issues/848) | Flying Dutchrat never melees | Fixed: 1.19 made it hover 4 blocks over the target (1.16: 1) and flee to the north-west after a throw (test) |
| [#847](https://github.com/AlexModGuy/Rats/issues/847) | Rat "fell from a great height" after the owner teleports | Fixed: fall distance reset on teleport to owner |
| [#870](https://github.com/AlexModGuy/Rats/issues/870) | Bucket upgrade works every tick (sound spam) | Fixed: fluid sounds at most once a second |
| [#864](https://github.com/AlexModGuy/Rats/issues/864) | The "disable plastic" config option is gone | Fixed: "Plastic in Recipes" config, glass recipes when off (both loaders' recipe conditions) (test) |
| [#867](https://github.com/AlexModGuy/Rats/issues/867) | Server lag with rats (1.20.1) | Measured (`tools/stress.sh`, below): 300 working rats +2.2 ms per tick (7.5 µs per rat), 4.4× a wild wolf. Fixed: area scans (expensive check first for every block), item search every 2 ticks, static maps that grew, navigation re-created every 3 s, stuck rats re-pathing forever (#887) |

## 2026-10-19 — NeoForge 1.21.1: the code compiles (2457 compile errors → 0)

Mechanical converters in `tools/port/` (imports, holders, 1.21 data, API renames, payloads, item NBT), then by hand.
What changed beyond renames, and why:
- **Data generators dropped**: the original generated its JSON with datagen classes; the generated JSON (converted to
  1.21 folders and formats, including the built-in Ratlantis datapack) is now the source. Tag classes keep only their
  `TagKey` constants.
- **Item data**: item NBT → `minecraft:custom_data` with the same keys (1.20.1 items keep their data, `ItemNbt`).
  Items stored inside combined upgrades and the black/white lists → `minecraft:container`, parsed once; the original
  parsed the NBT list every time a rat checked an upgrade (several times per tick per rat). 1.20.1 stacks are
  migrated on first read (`StoredItems`).
- **Capabilities**: the selected rat is a per-player map (it was never saved); block and entity item/fluid/energy
  handlers are registered with `RegisterCapabilitiesEvent`; lookups go through `RatsCaps`.
- **Network**: 19 `SimpleChannel` messages → payloads. Entity/block state (rat fluid, thrown block, curdler tank) now
  goes to the players tracking the entity/chunk, not to every player of the server.
- **Enums**: the rats spawn category (`rats:rats`), the Ratlantis rarity and the Pied Piper raider type are NeoForge
  enum extensions (`META-INF/enumextensions.json`, `RatsEnums`).
- **Data-driven 1.21 registries**: armor materials (registry entries; durability as item property, same values),
  banner patterns (`data/rats/banner_pattern`), jukebox songs (`data/rats/jukebox_song`), hero gifts (NeoForge data
  map `raid_hero_gifts`), entity type tags `can_breathe_under_water` (pirat boat) and `illager` (Pied Piper), item tags
  `meat` and `dyeable`.
- **Vanilla API moves**: projectiles (arrows take a pickup stack and weapon; the Ratlantis bow is vanilla's bow with
  `createProjectile`, so Power/Punch/Flame/Infinity work as enchantment effects), riding offsets → attachment points,
  eye heights → dimensions, dimension change → `DimensionTransition`, path evaluators → `PathfindingContext`,
  recipes → `RecipeHolder` / recipe inputs / codecs, loot conditions/modifier → `MapCodec`, follow-owner goal (the
  1.21 check is final: the rat keeps its own rules, so rats on their mounts still follow).

### Bugs of the original fixed on the way
- Client-bound packets `UpdateRatFluidPacket` and `SyncThrownBlockPacket` read the sender player, which is always null
  on the client: they never did anything (rats' carried fluid and thrown blocks were not synced).
- `UpdateSelectedRatPacket` crashed with a null rat when the selection was cleared.
- `SyncArmSwingPacket` trusted the item stack sent by the client (any plague scythe damage); the server now uses the
  item in the player's hand.
- `SyncPlaguePacket` sent the effect id as a byte (wrong past 255 effects); only the plague is synced, so no id.
- Projectiles fired from dispensers (cheese cannonball, rat capture net, vial of sentience) started at 0, 0, 0.
- #847: a rat teleported to its owner kept its old fall distance ("fell from a great height").
- `Animal.isFood` defaulted to wheat in 1.20.1; kept explicitly (1.21 made it abstract).

## 2026-10-20 — NeoForge + Fabric 1.21.1: common code, both loaders

The game code lives in `common/` (compiled against vanilla 1.21.1 / NeoForm) and calls the loader through
`dev.vladeezyy.rats.platform` (`Platform`, `ClientPlatform`); `neoforge/` and `fabric/` wire it up.

- **Registration**: `Registrar` / `RegistryEntry` keep `DeferredRegister` / `DeferredHolder`'s calls. NeoForge: deferred
  registers. Fabric: entries are queued and registered in NeoForge's order (attributes, data components, armor materials,
  then vanilla order, then modded registries), so suppliers see the same state on both. A `RegistryEntry` is not a
  `Holder`: vanilla APIs get `entry.holder()`, the registry's own reference (vanilla compares holders by identity).
- **Storages**: `ItemHandler` / `FluidHandler` / `EnergyHandler` (the methods of NeoForge 1.21.1's capabilities, own
  code). NeoForge adapts them to capabilities both ways; Fabric uses the mod's own handlers, vanilla containers
  (`InvWrapper` / `SidedInvWrapper`), the transfer API for other mods (fluids: 81 droplets per mB). Energy: NeoForge
  only (Fabric has no common energy API). Milk: NeoForge's milk fluid; Fabric registers `rats:milk` (tank-only fluid,
  milk bucket ⇄ bucket through the transfer API, the original's milk textures).
- **Events**: the original's Forge subscribers are `RatsEvents` / `RatsClientEvents` (vanilla arguments). NeoForge:
  `NeoForgeGameEvents`, `RatsNeoForgeClient`. Fabric: Fabric API callbacks plus mixins where Fabric has no event
  (target change, game events, item expiry, effects, healing, natural-spawn finalize, fishing, raid waves, loot
  modifiers; client: FOV, fog, living render, left click on air).
- **Data of NeoForge read on Fabric**: biome modifiers (`data/rats/neoforge/biome_modifier`, from Natura's port), the
  global loot modifiers, the hero gift data map (→ `GiveGiftToHero.GIFTS`), the built-in Ratlantis pack (the build copies
  it to `resourcepacks/ratlantis`). Enum extensions on Fabric: `MobCategory` / `Rarity` values added by mixin accessors;
  the Pied Piper joins raid waves by a mixin (0,0,1,0,0,1,1,2 per wave, as the NeoForge raider type).
- **Config**: `ConfigSpec` with ModConfigSpec's builder calls; NeoForge builds a real ModConfigSpec (same files),
  Fabric reads/writes the same TOML (from Natura's port).
- NeoForge extension overrides with vanilla types stay in the common classes without `@Override` (NeoForge still
  calls them); where vanilla has the same hook it is used instead (`getPickResult`, `onDestroyed(ItemEntity)`,
  `processBlock`, `decreaseAirSupply` for water-breathing rats, `goDownInWater` for the pirat boat, `setLevel` for the
  crafting table's `onLoad`).
- Hats and the Ratlantis armor bake their armor model once (the original baked a new model every frame for every
  entity wearing one).

### Bugs of the port fixed (found while splitting)
- **Global loot modifiers never ran**: the resource converter moved `data/forge/loot_modifiers/global_loot_modifiers.json`
  to `data/c/...` (it treated every `forge:` path as a common tag) and the condition `forge:loot_table_id` became
  `c:loot_table_id`. Cat morning gifts (raw rat / tiny coin), charged creeper chunks and the aristocrat's tiny coins
  never dropped. Now `data/neoforge/loot_modifiers/...` and `neoforge:loot_table_id`; the converter is fixed.
- **Ratlantis was always "disabled"**: the built-in pack was registered as `rats:ratlantis`, but the game checks the
  world's enabled packs for `ratlantis` (the original's id), so `RATLANTIS_DATAPACK_ENABLED` stayed false (Ratlantis
  items with the "disabled" tooltip, no Ratlantis fishing loot). The pack id is `ratlantis` again (1.20.1 worlds keep it
  enabled); the check also accepts Fabric's `rats:ratlantis`.

## 2026-10-20 — gameplay checks and the original's issues

`GameplayTest` (selftest, both loaders): scenarios on the dev server, each on its own patch of ground, with a timeout and
a line of detail when it fails. Every scenario of a bug was run once against the old code too (two of them passed there
and were rewritten: a bee rat that landed found a path; "came within reach once").

### Bugs of the port fixed
- The rat sack kept only its first rat (1.21 `custom_data` is a copy: the other rats were written into the copy).
- Ratlantis data: 1.20.5 number providers (`{"type": "uniform", "value": {...}}` → flat), the mob category in the biome
  spawners (`rats:rats`), `#c:tools/shear` in the pirat leaves loot, prismarine shards in the psychic upgrade recipe.
- Fabric: `MobCategory` / `Rarity` values missing from their codecs (mixin now adds them right after `$VALUES` in
  `<clinit>`); custom signs had no block entity data (vanilla's `isValidBlockState`).
- Packets checked who sends them: commands, upgrade visibility, rat tags and staff only for the rat's owner (or ops),
  dismount only for the rat's vehicle, dancing within 64 blocks, the crafting table only with its menu open.
- Tamed rats had the vanilla navigation until their first navigator check (5 s), and every check re-created it (the
  current path was dropped every 3 s). Now their own from the start, switched only when the kind changes.
- Tube shapes: built once per block state (a long string key per collision query before) in thread-safe maps.

### The original's bugs fixed (see the table above for the issues)
- #850/#945, #787, #838, #887/#818/#920/#902, #827, #870, #864, #871, #822, #848, #844, #907 — in the table.
- The ethereal rat's gravity came back every tick (`setNoGravity(isFlying())`), so it never floated either.
- The Flying Dutchrat fled to the north-west after every sword throw (`nextInt(6) - 12`; 1.16: `nextInt(15) - 7`).
- `RatMeleeAttackGoal.getAttackReachSqr` was dead since 1.20.2 (vanilla reach now counts the vehicle).
- Tube climbing: 1.19+ only had `onClimbable`, which climbs while the rat pushes against a wall; 1.12's lift is back.
- Plague beasts and clouds lost their owner (the Black Death) on reload: saved as "OwnerUUID", read as "Owner".
- Marbled cheese grass never spread: it looked for vanilla dirt and turned it into a short grass plant; now it spreads
  onto marbled cheese dirt like vanilla grass.

### World upgrade from 1.20.1 fixed (found on the 26.x port)
- Combined/list upgrades of 1.20.1 worlds keep their stored items in custom data as 1.20.1 wrote them ("Count",
  "tag"); the move into the container component parsed them as 1.21 stacks, so every stack became 1 item without its
  NBT. Now vanilla's item fixers (DFU, from data version 3465) bring each entry up first.

### Tests
`tools/selftest.sh` (both loaders): 31 → 41 checks. `JAVA_TOOL_OPTIONS=-Drats.selftest.only=a,b` runs the scenarios
whose names contain one of the parts. `tools/stress.sh` (server load, below), `tools/scenetest.sh -Pscene=perf`
(client FPS with 100 rats in view).

### Stress test (#867), NeoForge 1.21.1, dev server (Apple M-series), 2026-10-20
`tools/stress.sh` (`RATS=n`, `StressTest`): a stage of n cells, each with a carrier (two chests, refilled every 20 s),
a farmer (3x3 wheat around water) or a wanderer; mean tick time (`getAverageTickTimeNanos`, one value per 100 ticks)
with the stage empty, with n wild wolves, then with n tamed rats at work; JFR over the run, `tools/jfr_hot.py` lists
the Rats methods in the server thread's samples of the rat phase.

| Run | Empty stage | n wild wolves | n working rats | Items carried in 70 s |
|---|---|---|---|---|
| 100, before | 0.54 ms | (tamed: sitting, 0.53) | 1.22 ms | (not counted) |
| 100, after the scans | 0.50 ms | (tamed: sitting, 0.55) | 1.16 ms | 2848 |
| 300, after the scans | 0.91 ms | 1.42 ms | 3.31 ms | 8596 |
| 300, after the throttles | 0.99 ms | 1.56 ms | 3.23 ms | 8532 |

Rat phase in the profile (300 rats): path searches 31 % → 19 % of the server thread (the item search of gathering rats
every 2 ticks, 7 %, is gone), crop scans 8 % → 5 %; the rest is the vanilla mob tick (movement, collisions, goal
selection) and the carriers' two path searches per trip (one item per trip without the Platter, by design).
What changed: one pass over the search area with the cheap block checks first (crops, mining, bottler, shears,
fisherman, gardener, farm, quarry: the original listed every position and ran the break/protection check, an event,
for each block), searches back off 1→2→4→8× the harvest delay while they find nothing, the lumberjack tries trees
nearest first and keeps its canopy height itself (the static map grew with every trunk looked at), the tree flood fill
counts per call (another static map), tube shapes keyed by state (a string per collision query), the item search
throttled like vanilla's target goals.

Client, `tools/scenetest.sh -Pscene=perf` (NeoForge, 1600x900, no frame limit, a glass pen in view): empty stage
230 FPS, 100 tamed rats wandering 207 FPS (0.48 ms a frame, ~5 µs a rat), 100 wild wolves 232 FPS; a second run
204 / 178 / 207 FPS (rats −13 %). Wolves cost nothing visible on this GPU; rats' Rampart models with their layers do.


### The original's own mixins were not registered (found during the 26.1.2 port)
- `PiglinAiMixin` (a mob carrying a rat with the idol upgrade counts as wearing gold for piglins) and `WardenMixin`
  (wardens do not target rats with the sculked upgrade) sat in `common` but in no mixin config, so both upgrades did
  nothing. Now `rats.common.mixins.json`, loaded by NeoForge (`neoforge.mods.toml`) and Fabric (`fabric.mod.json`);
  two checks in `SelfTest`. Both loaders: `tools/selftest.sh` 43/43.

### The rat cage advancement accepted any item (found during the 26.3 port)
- `rat_cage_decoration`: the hammock and igloo criteria checked the used item with the 1.20 item predicate key
  `"tag"`, which 1.21 ignores, so any item used on a decorated cage counted. Now `"items": "#rats:hammocks"` /
  `"#rats:igloos"`.

### Pick block on five blocks did nothing on Fabric (found during the 26.3 port)
- The milk and cheese cauldrons, the decorated rat cage, the rat tube and the rat hole defined NeoForge's
  `getCloneItemStack(state, hit, level, pos, player)`, which Fabric never calls (and NeoForge 26.x has another
  signature): middle click gave nothing or the wrong item. Now they override vanilla's
  `getCloneItemStack(level, pos, state)`, which NeoForge's version calls too (`tools/port/fix_lost_overrides.py`,
  found with `tools/port/OverrideCheck.java`). A check in `SelfTest`.
- The Ratlantis portal on arrival read the worldgen heightmap of a loaded chunk, which 1.21 rebuilds every time (and
  logs as an error in dev); the final one now (on 26.x the worldgen one is gone and the portal ended at the bottom).

### Audit of every open issue of the original (73, 2026-10-29)
Each bug report checked against the port's code and, where it can be, with a test (`SelfTest`, `GameplayTest`,
`ClientScene`; `-Pwith_compat` adds Farmer's Delight on both loaders, Sodium/Iris/Lithium/FerriteCore/ModernFix/Jade on
NeoForge). The 17 issues of the table above stay as they are.

| Issue | Status in the port |
|---|---|
| [#946](https://github.com/AlexModGuy/Rats/issues/946) pickpocket never takes the last trade | Fixed: any offer (`nextInt(size - 1)` also threw for a trader with one offer). No automated test: the goal needs an online owner |
| [#944](https://github.com/AlexModGuy/Rats/issues/944) Pied Piper not a raider | Fixed: in `#minecraft:raiders` (a bell makes it glow) (check) |
| [#941](https://github.com/AlexModGuy/Rats/issues/941) halo does not show on a rat | Works in the port: the client scene puts one on a tamed rat (screenshot) |
| [#940](https://github.com/AlexModGuy/Rats/issues/940) rats spawn in the Deep Dark | Not in the port: the spawn biome tag has no Deep Dark (check) |
| [#936](https://github.com/AlexModGuy/Rats/issues/936) demon rats spawn on magma | As vanilla: magma lets fire-immune mobs spawn (zombified piglins too) |
| [#935](https://github.com/AlexModGuy/Rats/issues/935), [#860](https://github.com/AlexModGuy/Rats/issues/860) flying rats do not attack | Fixed with #822 (test for the bee and the flight upgrade) |
| [#860](https://github.com/AlexModGuy/Rats/issues/860) aquatic upgrade does not path under water | Works in the port (test: carries items between two chests at the bottom of a pool) |
| [#860](https://github.com/AlexModGuy/Rats/issues/860) mob filter resets when picked up | Ticked as fixed in the issue; filters are item components in 1.21 |
| [#929](https://github.com/AlexModGuy/Rats/issues/929), [#856](https://github.com/AlexModGuy/Rats/issues/856), [#837](https://github.com/AlexModGuy/Rats/issues/837) wild rats do not raid chests, rats do not spawn, chef rat ignores chests | Fixed in 8.1.3.2 / with #887 (tests) |
| [#926](https://github.com/AlexModGuy/Rats/issues/926), [#868](https://github.com/AlexModGuy/Rats/issues/868) farmer rats break young Farmer's Delight tomatoes | Fixed: a crop that is no `CropBlock` is ripe when bone meal no longer grows it and its age is at the maximum (test with Farmer's Delight on both loaders; the old code broke every young plant and filled the chest with seeds) |
| [#923](https://github.com/AlexModGuy/Rats/issues/923) sitting rat on a chicken mount dies of fall damage | Fixed in 8.1.3.2 (mounts no longer despawn under their rat, test) |
| [#922](https://github.com/AlexModGuy/Rats/issues/922) flying rats do not fly to a chest they cannot walk to | Fixed: a goal more than a block up makes a rat with a flight upgrade take off (test: a chest on a 4-block pillar) |
| [#919](https://github.com/AlexModGuy/Rats/issues/919) miner stops digging | The miner upgrades are switched off in the original 1.20.1 (not registered); the quarry rat works (test) |
| [#918](https://github.com/AlexModGuy/Rats/issues/918) ore doubling does nothing | Fixed: raw ores count (a mined ore drops raw iron since 1.17; only ore blocks did) (check and test) |
| [#917](https://github.com/AlexModGuy/Rats/issues/917) rat screen does not open | A Bukkit hybrid server's crash (`getBukkitEntity`); the port's `openGUI` does not use the owner |
| [#916](https://github.com/AlexModGuy/Rats/issues/916) picked-up items lose enchantments, damage and name | Fixed: the stack keeps its data and joins only the same item with the same data (test with and without the platter) |
| [#911](https://github.com/AlexModGuy/Rats/issues/911) cage z-fighting | Not reproduced in the client scene's cages |
| [#910](https://github.com/AlexModGuy/Rats/issues/910) angel rat comes back with 8 health | Fixed, and the cause was bigger in the port: a rat's inventory (upgrades, hat, held item) was not saved at all (`ItemStack.save` returns the tag in 1.21), so every rat lost them on reload. Tests: a save and load, an angel's return |
| [#904](https://github.com/AlexModGuy/Rats/issues/904) Pehkui: a rat on the head ignores the player's size | Open (compatibility; Pehkui has no 1.21.1 NeoForge build to test with) |
| [#897](https://github.com/AlexModGuy/Rats/issues/897), [#884](https://github.com/AlexModGuy/Rats/issues/884) combat in packs; only one attack upgrade used | One attack goal per rat is the upgrade API's design (`ChangesAIUpgrade`: the last goal of a type wins); melee and flying attacks tested |
| [#893](https://github.com/AlexModGuy/Rats/issues/893) world with Ratlantis does not load | Ratlantis on in every test world (portal test) |
| [#885](https://github.com/AlexModGuy/Rats/issues/885) StackOverflowError | 1.16; on 26.x the golem mount had one (fixed in 8.1.3.4); every mob now takes a hit in the self-test |
| [#872](https://github.com/AlexModGuy/Rats/issues/872) log a tamed rat's death | Vanilla logs named pets' deaths; not changed |
| [#855](https://github.com/AlexModGuy/Rats/issues/855) rat crafting table keeps leftovers (buckets) | Fixed: a hopper below takes the buffer's items no ingredient of the recipe uses (check) |
| [#851](https://github.com/AlexModGuy/Rats/issues/851) Cobblemon's mobs act like rats | Not reproduced in the code: the mod only gives golems, cats, ocelots and foxes a goal to hunt rats; its two mixins touch piglins and the warden |
| [#648](https://github.com/AlexModGuy/Rats/issues/648) ethereal rat under bedrock | Not reproduced; ethereal rats move in straight lines to their targets since #871 |
| [#932](https://github.com/AlexModGuy/Rats/issues/932), [#381](https://github.com/AlexModGuy/Rats/issues/381) | 1.16 and 1.12 versions |
| [#921](https://github.com/AlexModGuy/Rats/issues/921) typo "breeed" | Not in the 8.1.3 text |
| Suggestions: #933, #928, #925, #909, #861, #858, #741, #734, #677, #659, #609, #606, #567, #532, #467, #205, #197, #149, #144, #128, #115 | Feature requests, not bugs; the port keeps the original's features |
| [#947](https://github.com/AlexModGuy/Rats/issues/947) | Not a bug report |

New broad checks: every mob of the mod runs its AI and takes a hit; every upgrade (81) works on a rat under every
command; every block (89) is placed, ticks, saves, random-ticks and breaks (the garbage pile threw before the first
spawn tick: fixed).

### A right click on the plague doctor crashed the game (2026-10-29, reported on CurseForge)
`IllegalStateException: Cannot load Villager offers on the client`: `mobInteract` asked for the offers on both sides,
and 1.21 builds them on the server only (1.20.1 made them on the client too). The client now only answers; the server
opens the trade. Client scene check: a right click on a client-side plague doctor.

### Bugs of the original found by comparing with another 1.21.1 port (8.1.3.2, 2026-10-27)
Compared with ebaa67's "Rats Unofficial (Fixed)" (CurseForge 1549384), which fixed these on its own branch:
- Mount upgrades: the mount (a `MISC` mob) could despawn like any mob, 128 blocks from the player or at random past
  32, and the rat on it fell and died. Mounts are now persistent (a mount without its rat already discards itself).
- Tamed rats share the `rats:rats` spawn category with wild ones and were not persistent, so vanilla's spawner
  counted them: with many tamed rats wild rats stopped spawning, and garbage piles (they read the same counts, cap
  2 × 25) too. `TamedRat.requiresCustomPersistence()` is true, as for any mob that never despawns.
- Chef, Enchanter / Disenchanter and Archeologist upgrades ran their result on the client as well (every tick upgrade
  runs on both sides): the client put its own result into the rat's paws while the server still had the input, and
  the enchanter rolled its own enchantments. The result is now made on the server only; the progress still counts
  on the client for the particles.
- 1.21 enchantments go by item tags: the hats, the plague doctor and Black Death masks and the Ratlantis armor are in
  `#minecraft:head_armor` / `chest_armor` / `leg_armor` / `foot_armor`, the plague scythe, the cutlasses and the bagh
  nakhs in `#minecraft:swords`, the Ratlantis bow in `#minecraft:enchantable/bow` and `enchantable/durability`.
  Before, none of them took the enchantments their 1.20.1 category allowed (only the Ratlantis sword and tools).
- The mob filter preview made and rendered any mod's entity on the client unguarded; an entity that throws there
  crashed the game. Both steps are guarded now, a failing entity type gets no preview.
- Wild rats never raided a chest: `RatPathingHelper.canSeeOrDigToBlock` casts a ray to the target's center and took
  only a miss as "seen", but a chest stops the ray on its own face. A hit on the target block counts now (found by the
  new chest raid scenario; their port wrote a new goal for it).
- Quarry rats got stuck in the pit with their blocks: the rat node evaluator made quarry platforms open, and the walk
  evaluator tries a step up only where the cell ahead is blocked, so the path went under the staircase and never up
  it. The platforms stay blocked now; the scenario digs past two layers (> 50 blocks back in the quarry, 3047 ticks;
  before it stopped at ~47 for good). The scenes of `GameplayTest` float at y 120, so the quarry scene gets its own
  stone underneath.
- `SelfTest` stopped after 4000 ticks and dropped scenarios still running without a word; it now waits for the longest
  scenario and counts an unfinished one as a failure.
- Checked and unchanged: CTOV adds garbage heaps with `rats:garbage_pile`, `rat_trap`, `trash_can` and
  `rat_attractor` to its villages (all registered); the follow goal keeps the original's 20 / 28 block teleport
  distance (no 1.21 teleport every 12 blocks); the Pied Piper's spawn chance is the original's.
- Tests: `GameplayTest` gained mounts that ride and stay (golem, chicken, beast), tamed rats persistent, a chef that
  cooks, wild rats raiding crops and chests, a quarry rat digging past two layers, breeding in a cage with a
  lantern, and (on its own, `-Drats.selftest.only=plague,doctor,night`) the plague doctor drinking invisibility once a
  night; `SelfTest` checks the enchantment tags.

### CurseForge report of 2026-10-31 (ucigfufug), what 8.1.3.6 left
The full comment also names the aviator hat. Checked with `-Pscene=bugs` on both loaders of every version:
- "Broken chain texture on the rat attractor": the chains are two crossed planes cut out of `rat_attractor.png`; the
  holes are white and black transparent texels, so a solid layer draws white blocks in the chain. That was Fabric
  before 8.1.3.6 (no `render_type` reader). The scene now looks at the hanging attractor's chains up close against a
  lime wall and counts white/black pixels: 0 with the fix, 8 % with the reader turned off (fails as it should). The
  models, the texture and the blockstate are the original's; nothing references vanilla `block/chain` (26.x
  `iron_chain` only in the hanging sign recipe).
- "It connects to lanterns placed above": the original's `up` state is any non-air block above (`updateState`), the
  port keeps it on every version. Not changed.
- "The pumpkin hat on a rat has its top on the bottom": a vanilla carved pumpkin's bottom face uses the top texture
  (`block/orientable` sets `bottom` to `#top`), on any head, an armor stand's or a player's too; the rat layer is the
  original's (same transforms). Not a port bug, not changed.
- "Aviator hat rendering is broken (on rats)": the hats-off-the-head bug fixed in 8.1.3.6 (Fabric 1.21.1: 4225def;
  26.x: 45423c3). Seen level with the rats and from below on both loaders: on the head, as the item icon shows it.
- The scene's views from below were taken from inside the glass and the player fell from the side views (a creative
  player that touches the ground stops flying); both fixed, with armor stands wearing the same hats beside the rats.

### Self-test on a flat world (CI, 2026-11-01)
The quarry scenario failed once in CI on 26.3 NeoForge (32 blocks after 6000 ticks; alone and in every other run it
finishes after 3050–3075 ticks on both loaders). Every dug cell of the pit was non-air again except the platforms, and
the rat floated at y −0.49: a fluid had filled the pit. The scenes float at y 120, and CI makes a new random world
every run, so mountains (and their water) sometimes reach a scene; the other single gameplay failures seen in CI on
26.x (bee rat, farmer, lumberjack, mounts) fit the same cause. `tools/selftest.sh` now makes a flat world; the quarry
scenario's report names the blocks other than stone and platforms and the mobs around it.

### CurseForge report of 2026-11-11 (ucigfufug), on 8.1.3.6
- "Party hat, tubes, igloos and hammocks lack inventory rendering": 1.21.1 only. Since 1.21 the item renderer takes
  the tint's alpha too, and the original's item colors are RGB (dye firework colors, the party hat's 0x25C9E7): alpha
  0 drew those layers invisible, in the inventory and in hand. `RatsClientSetup.registerItemColors` makes every item
  color opaque now. 26.x takes the tints from the item models, opaque already. The bugs scene compares the hotbar
  slots of the four items with an empty slot (cheese as the control): all drawn with the fix; with the old colors
  0 of 2304 pixels differ from the empty slot (NeoForge 1.21.1).
- "The rattling gun appears to be unbreakable": as in the original, hits do not break it; sneak + right click (no rat
  in it or on the player) picks it up. On 26.x that click crashed the client: `interact` runs on the client too and
  cast its level to `ServerLevel` (ClassCastException). The same cast was in `Rat.mobInteract` (filth corruption on a
  rat that holds an item) and `Rat.aiStep` (a rat king transformation stopped on peaceful); all three check the level
  now. The scene clicks the gun for real (the sneaking goes through the local player's input: `LocalPlayer`
  reads the shift key from it, not the entity flag); the self-test picks it up on the server.
- "The rat on an arrow doesn't spawn a rat, it just drops the arrow": as in the original. Only an arrow that can be
  picked up lets its rat out, and a creative bow's arrows cannot; where it lands a plain arrow drops. Found on the
  way: the rat arrow dropped the bow it was shot from, so Power, Punch and Piercing did nothing; it keeps it now, and
  on 1.21.1 the hit reads Power from it (the 26.x hit is vanilla's). Self-test: a rat arrow a player shot lets a
  tamed rat out where it lands, drops a plain arrow and keeps the bow.
- Checked: 1.21.1 self-test (`-Drats.selftest.only=arrow,rattling`) 28/28 and bugs scene 18/18 on both loaders;
  bugs scene 18/18 on 26.1.2, 26.2 and 26.3, both loaders. With the old cast back, 26.3 NeoForge: 17/18, the click
  fails with the ClassCastException (the test catches it). CI (full self-test) passed on every branch.

### CurseForge report of 2026-11-21, on 8.1.3.8 (version and loader not named)
- "Interacting with the curdling station when it's empty crashes the game; filling it with a milk bucket still works,
  but the moment it turns to cheese the game crashes": 1.21.1 only, both loaders (`IllegalStateException:
  BufferBuilder was empty` from the screen's own buffer for a 0 px tank; fixed there). 26.x draws the tank's tiles
  with `GuiGraphicsExtractor.blit`, no buffer of its own, and does not crash: checked on 26.1.2, 26.2 and 26.3, both
  loaders, before any change.
- The bugs scene clicks the curdler for real in survival (`-Pscene=curdler` runs these steps alone): an empty hand on
  the empty curdler (the screen opens and draws), a milk bucket fills it, the cheese is made (a) with the screen open
  and (b) with it closed while the player looks at the curdler (its renderer, the milk bubbles), then the screen on
  the emptied tank and a shift click takes the two blocks; 20/20 on every 26.x branch and loader. The rattling gun
  step left the server player sneaking (the interact packet carries the shift key), so the curdler steps reset it;
  the gun check also counts the gun when the player picked it up before the check.
- The screen drew the vanilla title ("Curdling Station") and "Inventory" over its texture, under the milk tank (the
  1.21.1 screen overrides `renderLabels` without super and draws neither): `AutoCurdlerScreen` overrides
  `extractLabels` with nothing (8.1.3.9). The bugs scene screenshots (`scene_bug_curdler_*.png`) show no labels on
  both loaders.
- Checked on 26.3: bugs scene 40/40 and self-test 74/74 on NeoForge and Fabric; the curdler steps alone
  (`-Pscene=curdler`) 20/20 on both loaders before any change.

## 2026-10-20 — 26.1.2 (branch `mc/26.1.2`): NeoForge + Fabric

Rampart `1.0.0+26.1.2` (render states). Unobfuscated Minecraft, Java 25, NeoForge 26.1.2.121, Fabric API 0.155.3,
JEI 29.47. The common code went from 4459 compile errors to 0, then the loaders (NeoForge 76, Fabric ~40).

### What changed (beyond renames)
- **Rendering on render states and submits.** Every renderer extracts a state (`RatsMobRenderState`,
  `RatRenderState`, Rampart's `RampartLivingRenderState`) and submits through `SubmitNodeCollector`. Models drawn
  later read their pose from the state (Rampart) or are posed inside a custom-geometry submit (`PosedModels`: trap,
  trash can, bell, wheel, protector rats); shared models that differ per entity got one instance per use (rat king
  rats, idle and firing gun, Ratlantis armor per slot). Layers read the entity from the Rampart state
  (`EntityLayer`). Items and blocks in renderers go through `ItemModelResolver` / `BlockModelResolver` (`SubmitHelper`).
- Particles: `SingleQuadParticle` with fixed layers; the running rats are submitted from the world-overlay hook
  (particle groups are fixed in 26.x). Shaders: the Ratlantis portal and the glowing translucent type as
  `RenderPipeline`s, pride glints with their own texturing; the synesthesia effect is a `post_effect`.
- GUI on the extract API; the rat crafting table is an `AbstractRecipeBookScreen` with its own recipe book component
  modelled on vanilla's crafting one. 26.x clients have no recipes: the chef/archeologist/cauldron recipes are synced
  (NeoForge `OnDatapackSyncEvent.sendRecipes`, Fabric `RecipeSynchronization`) and read by JEI from `ClientRecipes`;
  the table's guide result comes through the menu's container data.
- Items: `assets/rats/items` definitions (`tools/port/convert_26.py`): the overrides as `select` / `range_dispatch`
  / `condition` on our properties (`rats:rat_count`, `rats:special`, `rats:soul`) and vanilla's (trims, bow), the item
  colors as tints, the block entity items as `minecraft:special` models (`rats:block_entity`), spawn eggs with
  textures made from the 1.21.1 template and the original's colors.
- NeoForge capabilities are the transfer API: our item, fluid and energy handlers are exposed as transactional
  `ResourceHandler`s (changes rolled back from a snapshot when a transaction aborts), other mods' handlers are used in
  a root transaction per call (`NeoForgeTransfer`).
- Data: recipes with string ingredients, global loot modifiers without the list file, trim materials without
  ingredient/model index (the items provide them), the Ratlantis dimension type, noise router, biome and flower patch
  in the 26.1 formats, game rule keys `gamerule.rats.*`, `minecraft:chain` → `iron_chain`, `c:music_discs`.

### Bugs found and fixed
- The original's **common mixins were not registered** in the 1.21.1 port either: the idol upgrade did not keep
  piglins calm, wardens hunted rats with the sculked upgrade. Now `rats.common.mixins.json` on both loaders (also on
  `main`), with tests.
- Server crash in 26.x: two upgrade items passed client models as `Model` in their render methods, and the bytecode
  verifier loaded client classes on the dedicated server. The submits moved to the client layers; all server classes
  are checked with `tools/port/ServerLinkCheck.java` (links every class on the server jar).
- NPEs in the Ratlantean automaton, the Flying Dutchrat, the rat beast mount and the feral Ratlantean: in 26.x the hit
  can kill the target and clear it before the knockback; the target is kept in a local now.
- The Ratlantis portal searched the ground with a worldgen heightmap that 26.x does not keep in loaded chunks (the
  portal would land at the bottom of the world); now `WORLD_SURFACE`.
- Client crashes and data errors found by the client scene: the Dutchrat bell ticked on the client with a cast to a
  server level (also the rat, the laser portal, the sirens and the automaton head: they use the level's difficulty
  now); the demon upgrade switch recipe could not be sent to clients (JEI syncs crafting recipes; its network codec
  encoded one fixed instance); the humanoid `hat` part is a child of `head` in 26.x (black death, hats); the Ratlantis
  trim materials moved from the Ratlantis pack to the mod's data (the gem and the ingot provide them, a missing
  material stopped worlds without Ratlantis from loading); the pirat sign items take their block's name.
- **The plague doctor crashed the server on its first tick** (reported for 8.1.3.2+26.3, Fabric; all 26.x, both
  loaders): 26.x `TemptGoal` reads its range from the `minecraft:tempt_range` attribute, the doctor did not have it.
  Now 10 (the fixed 1.20.1 range); `SelfTest` runs the AI of every mob of the mod a few ticks.
- **Any damage to a golem mount overflowed the stack** (`StackOverflowError` in `RatGolemMount.hurtServer`, seen on
  CI): the 26.x port called `super.hurtOrSimulate`, which comes back to `hurtServer`; now `super.hurtServer`. The
  mob check of `SelfTest` hits every mob once.
- Flaky scenarios on CI: the mount scenarios got a 25-block pen (in the 15-block one most stroll targets were behind
  the glass) and 3600 ticks; the ground-gathering scenario counts any item (the lumberjack scenario next door drops
  leaf litter there on 26.x, the rat took that first).

### Tests
- `tools/selftest.sh` (26.x dev servers pause after 60 s without players: the script sets
  `pause-when-empty-seconds=0`; `-Ponly=<part>` runs chosen scenarios): **NeoForge 43/43, Fabric 43/43** (the three
  regression scenarios from `main` and the two mixin checks included). The #848 scenario's target is unhurt by
  resistance V instead of invulnerable: 26.x mobs drop invulnerable targets.
- `tools/scenetest.sh` (dev client, new world, screenshots): Fabric 5/5; NeoForge 4/5 before the sign name fix (the
  translation check is the same code on both loaders). All 28 mobs, the blocks and the inventory without missing
  textures, JEI loads.

### Stress test, NeoForge 26.1.2, dev server (Apple M-series), 2026-10-20
`RATS=300 sh tools/stress.sh`: empty stage 4.88 ms, 300 wild wolves 8.67 ms, 300 working rats 10.02 ms mean tick (9463
items carried). The 26.x dev server is much slower on the same machine than 1.21.1 (empty stage 0.99 ms there, wolves
+0.57 ms), so the versions are compared to vanilla within the run: the rats add 1.36× what the wolves add here (+5.14
ms against +3.79 ms) (1.21.1: 3.9×, +2.24 ms against +0.57 ms). Rat phase profile: path searches 14 %, the rest the
vanilla mob tick (movement 24 %, goal selection 22 %) and dropped items (17 %).
`sh tools/scenetest.sh -Pscene=perf` (1600x900, no frame limit): empty stage 171 FPS, 100 tamed rats wandering 140 FPS,
100 wild wolves 145 FPS (rats −3.5 % against wolves; 1.21.1: −10 %).

### Found during the 26.3 port (26.x)
- Pick block: 26.x vanilla takes `getCloneItemStack(level, pos, state, includeData)` (the merged 1.21.1 fix uses it here).
- Thrown blocks were no longer solid for other entities: `canBeCollidedWith` takes the other entity since 1.21.2.
  Checks in `SelfTest`.

## 2026-10-20 — 26.2 (branch `mc/26.2`, on `mc/26.1.2`)

NeoForge 26.2.0.93, Fabric API 0.161.0, JEI 30.47, Rampart `1.0.0+26.2`. 115 compile errors in common, 1 in NeoForge,
none in Fabric.

### What changed
- Structure processors are an interface with `codec()`; the processor registry holds their `MapCodec`s
  (`CopyInputStateRuleProcessor`: the rule reads the world state itself, the template state comes from the processed
  block info).
- Advancement triggers and predicates moved (`advancements.triggers`, `advancements.predicates`); entity type
  constants are in `EntityTypes`; `knockback(power, x, z, source, damage)`; `isBaby` is final (the demon rat's
  override went: it is never a baby); the strider navigation's lava path type check is vanilla's now.
- Screens, toasts and the HUD are under `Minecraft.gui` (`gui.screen()`, `gui.setScreen`, `gui.hud`); the plague hearts
  read the heart state from `Hud` (access transformer / widener moved).
- Render pipelines take bind group layouts (`BindGroupLayouts.*`, vertex bindings, primitive topology); the shaders
  are unchanged. `MobCategory` has a debug abbreviation (`RAT` for the rats' category). NeoForge has no name tag
  distance hook any more.
- Data: entity predicates are maps of registered sub-predicates (`minecraft:entity_type`, `minecraft:flags`,
  `minecraft:type_specific/fishing_hook`, ...); tree configurations need `below_trunk_provider` (the Ratlantis trees get
  vanilla's rule: dirt unless the block is in `#cannot_replace_below_tree_trunk`). Both in `tools/port/convert_26.py`.

### Tests
- `tools/selftest.sh`: NeoForge 43/43, Fabric 43/43. `tools/scenetest.sh`: NeoForge 5/5, Fabric 5/5 (all 28 mobs, blocks,
  inventory, 488 translations). `tools/port/ServerLinkCheck.java` on the 26.2 server jar: no server class needs a
  client class.
- Stress, NeoForge 26.2 dev server, `RATS=300 sh tools/stress.sh`: empty stage 2.87 ms, 300 wild wolves 7.95 ms, 300
  working rats 9.61 ms mean tick (9494 items carried); the rats add 1.33× what the wolves add (+6.74 ms against +5.08
  ms; 26.1.2: 1.36×).

## 2026-10-20 — 26.3 (branch `mc/26.3`, on `mc/26.2`)

NeoForge 26.3.0.94, Fabric API 0.164.0, JEI 31.16, Rampart `1.0.0+26.3`. 131 compile errors in common after the renames, 9 in
NeoForge, 3 in Fabric. The big part is data: worldgen, loot and advancements have new formats.

### Data: `tools/port/convert_263.py`
- One converter for everything that changed, run after `convert_26.py`, safe to run again. Each converter is checked
  on vanilla: `--check` converts the 26.2 client jar's data and compares it with the 26.3 jar's (loot 1349/1355,
  advancements 1683/1688, processor lists 40/40, dimension types 4/4; what differs is Mojang's own content edits).
- Ratlantis worldgen: configured features → `worldgen/feature` (config inline, block states `{id, properties}`,
  providers renamed), the carver is a vanilla `minecraft:cave` (26.3 cave fields; Rats' own carver only turned the
  water check off, which 26.3 does not have), density functions renamed (`input`, `left/right`, `gradient`, `noise`,
  `cache`, `minecraft:end/islands`, cell sizes on `interpolated`), the surface rule is a material rule
  (`worldgen/material_rule/ratlantis_noise_gen.json`), aquifers an object of their own, `chunk_surface_level`, the
  beardifier is part of `final_density` now (the baron runway and the Dutchrat ship still blend into the terrain).
- Biome spawns are the `natural_mob_spawns` attribute, spawner counts int providers (also in structure overrides and
  the NeoForge biome modifiers, which Fabric reads too).
- Loot: typed conditions and functions, one `condition`, `modifier`; the global loot modifiers have one `condition`
  (Fabric's reader too). Advancements: one condition per entity/location, `blocks`, `recipes`.
- Cooking: `cookingtime` is required; blasting and smoking take 200 ticks like vanilla's 26.3 recipes (the blast
  furnace's speed comes from the fuel now), Rats' 100 tick ones would have been four times as fast as smelting.
- Trims: `palette_id` (`rats:trim/oratchalcum`, `rats:trim/gem_of_ratlantis`), palettes in `textures/palettes/trim`, the
  items atlas on `minecraft:trim_base`, no `armor_trims` atlas. The Ratlantis dimension type got vanilla's straw bed
  rule.

### Code
- Features are records with their own codec registered as feature types (`MarblePileFeature`, `RatlantisRuinFeature`
  with its configuration inside), keys are `ResourceKey<Feature>`; the pirat tree grower takes weighted lists; the trunk
  placer gets the tree feature; `RatsCaveCarver` and the unused surface rule constants went.
- Tools without tool classes: the Ratlantis axe, shovel and hoe are items with `Properties.axe/shovel/hoe` (block
  transformer components). The hoe still tills 3x3 for one damage, through the transformer's data (NeoForge adds its
  data map ones). Pirat logs are stripped through `neoforge:transformables` / Fabric's `BlockTransformerHelper`.
- Composting and furnace fuel are item components: the Rats items keep their compost chances; the pirat wood items,
  signs, boats, sapling and pied wool burn like vanilla's oak items and wool (26.2 got that from the wood tags; the
  original's pirat logs never burned, they do now like every log).
- `ModConfig.Type.COMMON` is `LOCAL`; the file is still `rats-common.toml`. NeoForge loot modifiers take one optional
  condition. Advancement triggers take a loot condition holder.
- Rendering: glint passes are `trimmedArmorGlint` / `patternedShieldGlint`, the portal pipeline binds `PROJECTION` and
  `DYNAMIC_TRANSFORMS`, the portal shader uses `#include` and explicit locations; the synesthesia post effect goes into
  the local player's post effect list (no `setPostEffect`); no GLFW (SDL key codes from `InputConstants`).
- Smaller: `drop(..., Prediction)`, `setInvulnerableTime`, `setPermanentlyInvulnerable`, `isSwinging()`,
  `swing(hand, SwingAnimation, ...)`, `BonemealSource.MOB`, push reactions renamed, `BLOCKS_MOTION` tag, `SignItem` →
  `StandingAndWallBlockItem` with sign text, leaves with an ambient sound player, list packets written by hand.

### Bugs found and fixed
- **Flying rats stood still in the air when attacking** (#822 test): 26.3's melee goal moves with
  `moveTo(target, reach, speed)`, the flight and ethereal navigations only overrode `moveTo(target, speed)`. Both
  overloads now.
- `tools/port/OverrideCheck.java` (new) lists methods that no longer override anything after an update. It found:
  - **pick block** on the milk and cheese cauldrons, decorated cage, rat tube and rat hole used NeoForge 1.21.1's
    `getCloneItemStack(state, hit, level, pos, player)`, which nothing calls on Fabric (any version) or NeoForge 26.x:
    vanilla's override now (`tools/port/fix_lost_overrides.py`, also on `main`);
  - thrown blocks were no longer solid for other entities in 26.x (`canBeCollidedWith(Entity)`).
- The rat cage advancement accepted any item for the hammock and igloo criteria (1.20's `"tag"` key in item
  predicates, ignored since 1.21): fixed on `main`, the converter turns such keys into `"items": "#tag"`.

### Tests
- `tools/selftest.sh`: NeoForge 45/45, Fabric 45/45 (two new checks: pick block, thrown blocks). `tools/scenetest.sh`:
  NeoForge 5/5, Fabric 5/5 (28 mobs, blocks, inventory, 488 translations, no errors in the log).
  `tools/port/ServerLinkCheck.java` on the 26.3 server jar: as on 26.2, only the client branches of four packet
  handlers (anonymous classes the dedicated server never loads) reference client classes.
- Stress, NeoForge 26.3 dev server, `RATS=300 sh tools/stress.sh`: empty stage 1.42 ms, 300 wild wolves 2.23 ms, 300
  working rats 9.25 ms mean tick (9452 items carried). Vanilla wolves are far cheaper in 26.3 (+0.81 ms against +5.08
  ms on 26.2), so the old ratio does not compare; the rats add +7.83 ms (26.2: +6.74 ms). Profile (`tools/jfr_hot.py`):
  vanilla movement and collisions 29 % of the server thread, path finding 14 %, goals 22 %, items on the ground 16 %;
  no Rats method with notable time of its own.
- FPS, `tools/scenetest.sh -Pscene=perf`, 26.2 and 26.3 one after the other on the same machine state (slower than the
  earlier runs): 26.2 empty 70, 100 rats 52, 100 wolves 55 FPS; 26.3 63 / 53 / 59 FPS (rats −5…−10 % against wolves,
  as before).

### CurseForge report of 2026-11-22: "Ratlantis is not active in my world"
- The README says Ratlantis is on by default, the code kept the original's `false` for "Ratlantis Datapack Enabled by
  Default". Every earlier version wrote that `false` into `config/rats-common.toml` (the config writes all its
  defaults), so nobody chose it and a new default alone would not reach existing installs. The option is a new key
  now, "Ratlantis Datapack Always On" = `true`; the old key is not read, and both loaders drop it from the file on
  the next save. The option makes the pack required, as in 1.20.1: on in every world, an existing one included,
  after a restart. Checked with the config and a world of the released version: after the update the pack and the
  dimension are on.
- Both loaders read `config/rats-common.toml` before the pack is built (Fabric: `FabricConfig.load` before
  `registerBuiltin…` in `onInitialize`; NeoForge: the config is loaded before `AddPackFindersEvent`, which builds the
  pack each time a pack repository is made). The self-test checks it: the pack is required exactly when the option is
  on, the option on means the pack on, the pack on means the dimension exists, and it logs the state.
- Checked on dev dedicated servers, both loaders: default config and a new world → pack on, `rats:ratlantis` exists,
  the portal takes a mob there; option `false` → no pack, no dimension, no errors; that world with the option switched
  to `true` → pack and dimension on after the restart; option `false` and `/datapack enable "ratlantis"` (NeoForge) or
  `"rats:ratlantis"` (Fabric, the quotes are needed) → the pack is on at once, the dimension only after a restart, and
  until then twelve biome tags fail to load (`Couldn't load tag minecraft:has_structure/mineshaft …`: they list the
  Ratlantis biome, which is not registered yet).
- Fabric dedicated server: the first start writes the packs it enabled into `initial-enabled-packs` of
  `server.properties` (Fabric API's default data configuration), so with the option turned off later a new world still
  got the pack. README: drop `rats:ratlantis` from there too.
- The tooltip on Ratlantis items in a world without it names the real option and file (all languages).
- Rampart minimum 1.1.0 (`>=1.1.0` in fabric.mod.json, `[1.1.0,)` in neoforge.mods.toml). A 26.3 Fabric player had
  giant models with tiled UVs on Rampart 1.0.1 (Rampart #1: the vanilla cubes were built with a 1×1 texture, and
  Sodium builds its own cubes from those arguments). The fix shipped in 1.0.2, but Rats 26.x is built and tested
  against 1.1.0 (it also copies young/attack/riding to the models before setupAnim), and 1.1.0 is published for
  26.1.2, 26.2 and 26.3. Published versions read `1.1.0+<mc>` (Fabric, build metadata ignored) and `1.1.0` (NeoForge).

## 2026-12-24 — the Ratlantis bow, and a code audit

### CurseForge report of 2026-12-24: "can't enchant the Ratlantis bow or repair it with oratchalcum"
- Two causes. (1) Since 1.21 enchantments go by item tags, and the tags with the Ratlantis gear (`enchantable/bow`,
  `enchantable/durability`, `swords`, `pickaxes`, `axes`, `shovels`, `hoes` and the four armor tags) were only in the
  built-in Ratlantis datapack: in a world without it nothing of Ratlantis could be enchanted. They are normal data now.
  (2) On 26.x the enchanting table wants the `enchantable` component, which only items with a tool or armor material got:
  the bow has it now (1, as vanilla's bow).
- **Differs from the original:** oratchalcum ingots repair the bow (in 1.20.1 only another bow did, as with vanilla's bow).
- The other tags of the pack (`mineable/*`, `needs_*_tool`, wood, boats, trims, `c:`, entities, biomes) stay in it, as in the
  original: they matter for things that only exist in Ratlantis worlds.
- Every other weapon, tool, armor piece, mask and hat with durability was checked through the real menus: enchanting
  table, anvil with books, repair with its material (`EnchantTest`). On 26.x the table also takes hats without
  durability; harmless, left.

### Code audit
The server code, the platform code of both loaders and the client code were read. Each point marked
(t) has a check in the self-test that failed before the fix (`AuditTest`, `GameplayTest` "audit: ...").

Crashes:
- (t) a placer rat with a ladder, dispenser, observer, barrel, stairs or a shulker box crashed the server (a player's place
  context without a player). It places like a dispenser now, which also keeps the contents of a shulker box.
- (t) two mobs or players in Ratlantis armor answered each other's thorns without end: stack overflow.
- (t) asking for a rat hole's drops without its block entity threw; (t) a broken mob id in the mob filter packet threw.

Lost or doubled items and data:
- (t) a rat's screen stayed valid when the rat was gone or far away; the upgrade combiner's too.
- (t) the upgrade combiner stored the whole stack of upgrades and took one, counted a second result onto the first (its
  upgrades were lost), and hoppers could not take the result (the side asked for the fuel slot).
- (t) the rat crafting table emptied its result slot when the progress was past the time of a faster rat and there was
  nothing to craft; the result was not dropped when the table was broken. A renamed table was called "[name]".
- (t) a block thrown by the Neo-Ratlantean landed as a block and as an item, and replaced a chest it fell on. It takes no
  blocks without mob griefing now.
- (t) a rat arrow saved in flight lost its rat; (t) the sides of a rat's deposit and pickup points were not saved.
- (t) a capture net whose thrower had left dropped a sack every tick.
- Traps, rat holes, chests raided by rats, the combiner and the wheel did not mark their chunk as changed.
- (t) a dispenser gave a rat trap its own stack of cheese: a single piece vanished, a bigger stack was doubled.

Behaviour:
- (t) synesthesia gave no absorption (since 1.20.2 it is capped by an attribute that is 0 by default).
- (t) husks and jungle skeletons rolled the archeologist hat on every load, over any helmet, also on the client.
- (t) the party hat could not be worn on Fabric, and on 26.x on neither loader.
- (t) dead plague beasts were never counted off (constant beast spawns); (t) the aviator hat stacked.
- The rat wheel kept a dead or unloaded rat running; a plague doctor whose food was swapped munched for ever; the last
  entry was never picked in some random choices; ender rats could not teleport below y 0; Ratlantis ruins did not
  follow the world seed; energy and fluid deliveries stopped and started every other tick.
- Packets: the patrol path length, the staff's side and radius are limited.

Server time and memory:
- Combined upgrades: all 27 stored stacks were copied for every question about a rat's upgrades; now read once per change.
- Chef, archeologist and ore doubling rats looked through all recipes every tick; now once a second for the same item.
- The rat crafting table looked through all crafting recipes on every change of its buffer (up to 20 times per craft);
  now only for another grid. A rat on a table sent an entity event every tick; now on a change.
- A felled tree went over its crown once per log. The breeding lantern and the empty wheel searched for rats every tick.
- The selected rat of a staff kept every player object that ever joined, with its level; the mob filter's previews kept
  the client's old worlds.

Only on 26.x (from the port, not in the original):
- (t) every rat turned blue when its chunk or world was loaded: the variant is a string, and `contains(key, type)`, which
  no longer exists, had become a check without the type, so it was read as a number (0 = blue). Rats that were loaded by
  8.1.3.11 or older are saved as blue: their old color cannot be restored.
- (t) the rat crafting table crafted from items that were already taken out (`StackedItemContents` was never cleared).
- The table looked through every recipe of the game (26.x lists all types together) on each change of its slots.
- 26.1 changed the argument order of `Mth.clampedLerp` to (factor, min, max), with no compile error: the radius staff's
  slider always set the largest radius, and the paddles of the pirat boat moved wrongly.

Not changed, for the record:
- `PiratWanderGoal`: its target is always null in the original, so pirats never wander on water by themselves.
- `RatQuarryMenu` shows 54 of the quarry's 64 slots; `DutchratBellBlockEntity.ticksToExplode` is not saved.
- `AbstractRat.aiStep` refreshes its dimensions every tick; the crafting table looks for its rat every tick.
- `RatRaidChestsGoal` plays the chest sound every tick while a rat stands at the chest.
- `RatTreeUtils.getLogsToBreak` is recursive (deep only for very large trees).
- `MarblePileFeature` never faces its last direction (changing it would change world generation).
- `RatTubeBlock` drops its item only when a player breaks it.

## 2026-12-24 — 26.4 (branch `mc/26.4`, on `mc/26.3`)

NeoForge 26.4.0.34-beta, Fabric API 0.169.4 (Loader 0.20.1), JEI 32.5.0.16, Jade 26.4.3, Rampart `1.1.0+26.4`, Loom 1.19.7,
ModDevGradle 2.0.151. The jars are for 26.4 only (26.4.1 is not tested).

### Data: `tools/port/convert_264.py`
- Ratlantis: `interpolated` density functions → `upscale` with a cell size per axis; noise settings have no default block
  any more, the material rule ends with stone.
- The entity type tag `freeze_immune_entity_types` → `immune_to_freezing`.
- Dispensers: `data/rats/dispense_behavior/*.json` with the mod's own behaviour types (`RatsDispenserRegistry`), the items
  name theirs in `Properties.dispensed`. Dyes (for rats) get it through NeoForge's and Fabric's default component events
  and fall back to dropping, as before. Spawn eggs need `.dispensed(SPAWN_EGG)` now.
- The synesthesia post effect uses `core/screentriangle`.

### Code
- `tools/port/port_264.py` did the mechanical part: `Clamp.clamp` for the removed `Mth.clamp` (`Math.clamp` throws when the
  minimum is over the maximum, e.g. the last index of an empty list), GUI methods that only get the graphics, `Slot`
  sections.
- `canBeAffected` is final: the poison resistance of the rat upgrades and of the mounts is in `addEffect` /
  `forceAddEffect`.
- The Ratlantis portal and the glowing translucent layer have one dynamic pipeline per stage of "Improved Transparency".
- Renderers, screens, particle providers, tints and item model types are registry entries (`RegisterEvent` on NeoForge,
  `BuiltInClientRegistries` on Fabric).
- Access widener: seven entries for members that no longer exist are gone (only `gradlew build` checks this, dev runs do
  not).
- NeoForge menus send their extra data from the `MenuProvider`. The Fabric milk fluid has `Fluid.Properties`.

### Bugs found and fixed
- The strider mount overflowed the stack on its first tick: 26.4 calls `checkFallDamage` from `applyEffectsFromBlocks`,
  which the mount's copy of the old strider code called back.
- A flying rat would have collected fall distance (counted before `checkFallDamage` now): it is reset while it flies.
- The scene test opened mod tabs with `selectTab`, which finds tabs of the open page only in 26.4: it drew the vanilla tab
  instead. It opens the page now and checks the first item.

### Tests
- Self-test 109/109 on both loaders. Client scenes on both: `main` 10/10, `bugs` 40/40, `curdler` 20/20, `reports` 20/20 (with
  the Ratlantis portal in "Improved Transparency"), all on Vulkan, `main` and `reports` also on OpenGL. `tools/nettest.sh` 12/12 on both.
- Mixin targets, `OverrideCheck` and `ServerLinkCheck`: nothing new against 26.3.
- Stress, NeoForge, `RATS=300 sh tools/stress.sh`, one after the other on a quiet machine, two rounds each (mean tick):

  | | empty | 300 wolves | 300 working rats |
  |---|---|---|---|
  | 26.3 at 8.1.3.11 (before the audit), one round | 1.29 ms | 7.78 ms | 11.53 ms |
  | 26.3 | 1.44 / 1.52 ms | 7.21 / 7.91 ms | 11.83 / 11.67 ms |
  | 26.4 | 1.33 / 1.27 ms | 7.45 / 7.51 ms | 10.01 / 11.74 ms |

  26.4 is not slower than 26.3; the 1.8 ms between its two rounds is the noise of this test. The audit changed nothing
  measurable here: what it made cheaper (chefs, archeologists, ore doubling, combined upgrades, crafting tables, lanterns)
  is not in this scene. The 26.3 numbers further up (2.23 ms wolves, 9.25 ms rats) are not comparable: 8.1.3.11 itself
  measures 7.78 / 11.53 ms now.
- FPS, NeoForge, `-Pscene=perf`, both on **OpenGL**, one round: 26.3 empty 64, 100 rats 54, 100 wolves 55; 26.4 62 / 49 / 51
  (rats -2 % and -4 % against wolves). The empty stage and the wolves lose 2-4 FPS too, so most of the difference is the
  game's (26.4 has "Improved Fog" on by default). 26.4 draws with Vulkan by default, which is held at 120 FPS on this
  Mac: set `preferredGraphicsBackend:"opengl"` in `options.txt` for a comparison.
