# ShatteredCitadels

Five destructive bosses, each in its own citadel. Beat the four gatekeepers and the End tears open on the exact spot where the last one died. Inside waits the **Awakened Ender Dragon**.

Fabric mod for **Minecraft 26.1.2**. Mod ID: `shatteredcitadels`

## What you need

| | Version | Needed? |
|---|---|---|
| Minecraft Java Edition | 26.1.2 exactly | Yes |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.20.1 or newer | Yes |
| [Fabric API](https://modrinth.com/mod/fabric-api) | the file made for 26.1.2 (tested with 0.155.5+26.1.2) | Yes |
| Java | 25 | Yes (most launchers install it for you) |

**No other mods are needed.** The models and animations are built in, so there is no GeckoLib or similar to install.

**Multiplayer:** the server *and* every player need this mod and Fabric API. It adds new mobs and blocks, so nobody can join without it. That also goes for friends on a phone launcher. Phones have not been tested.

## Install

1. Install Fabric Loader for 26.1.2.
2. Put `shatteredcitadels-1.0.0.jar` and the Fabric API jar into your `mods` folder.
3. Start the game. **Make a new world**, or travel to land nobody has visited yet: citadels only appear in newly generated land.

---

## Test it in 10 minutes

Create a world with **Allow Commands: ON** and difficulty **Easy or higher** (seals sleep in Peaceful).

Bosses ignore Creative players, so fight in Survival. To survive the test, run:

```
/gamemode survival
/effect give @s minecraft:resistance infinite 4
/effect give @s minecraft:regeneration infinite 4
```

### A. Does it work at all?

```
/citadels status
```
You should see `0 of 4 citadel bosses` and five names.

### B. See a citadel and wake its boss

```
/locate structure shatteredcitadels:bastion_colossus
```
Click the coordinates to teleport. Walk to the glowing **Citadel Seal** in the middle. When you are about 14 blocks away, a ritual starts and the boss appears.

To put a citadel right where you stand instead:
```
/place structure shatteredcitadels:bastion_colossus
```

The five names: `bastion_colossus`, `caldera_forgemaster`, `storm_herald`, `abyssal_monolith`, `world_shatterer`

### C. The main loop: 4 kills → portal → dragon

1. Mark three bosses as beaten:
   ```
   /citadels setkill bastion_colossus true
   /citadels setkill caldera_forgemaster true
   /citadels setkill storm_herald true
   ```
2. Summon the fourth on open ground:
   ```
   /citadels summon abyssal_monolith
   ```
3. Kill it by fighting, or with:
   ```
   /kill @e[type=shatteredcitadels:abyssal_monolith]
   ```
4. Watch the spot where it died. A purple boss bar fills for 8 seconds, then the End portal opens there.
5. Jump in. Within a few seconds the vanilla dragon is replaced and the boss bar reads **Awakened Ender Dragon - Crystal Aegis**.
6. Break the crystals first. While any are left, the dragon takes only 20% damage.
7. To skip the fight and test the ending:
   ```
   /citadels defeat_dragon
   ```
   After the death animation the exit portal opens and everyone in the End gets loot.

### D. Start over

```
/citadels reset
```

---

## All commands

| Command | What it does | Who |
|---|---|---|
| `/citadels status` | Shows which bosses are beaten and whether the End is open | everyone |
| `/citadels setkill <boss> <true\|false>` | Marks a boss (or `awakened_dragon`) as beaten or not. Does not build a portal | operator |
| `/citadels summon <boss>` | Summons a boss 10 blocks ahead. `awakened_dragon` works only in the End | operator |
| `/citadels spawn_portal_here` | Builds the End portal in front of you and unlocks it for you | operator |
| `/citadels defeat_dragon` | Makes the Awakened Dragon die the normal way | operator |
| `/citadels reset` | Clears all progress | operator |
| `/citadels reload` | Reads the config file again | operator |

If the server console runs a command, it applies to the shared `world` tally.

## The bosses

| Boss | Citadel | Found in | Attacks |
|---|---|---|---|
| Bastion Colossus | Sunken Bastion | plains, forests, swamps | shockwave rings (**jump over them**), boulders, ram, fissures |
| Caldera Forgemaster | Scorched Caldera | desert, badlands, savanna | hammer, magma mortar, furnace breath, eruptions |
| Storm Herald | Storm Spire | taiga, snow, meadow, windswept hills | marked lightning, blink strike, gale, rotating storm wheel |
| Abyssal Monolith | Ruin Core | dark forest, pale garden, jungle, some forests and swamps | void beam, homing orbs, gravity well, collapsing floor, minions |
| World Shatterer *(optional, rarer)* | Shattered Crown | plains, desert, snow, savanna, taiga | a mix of the above, plus meteors and ten fissures at once |

- Every attack is announced on the ground or by the boss's pose before it lands.
- Bosses get faster and use new attacks below two thirds and below one third of their health.
- A single hit takes at most 8% of a boss's health, so very strong modded weapons cannot end the fight in one shot. You can change this.
- If everyone dies or leaves, the boss disappears after 30 seconds and the seal is ready again.
- Use an **Eye of Ender** on a beaten seal for a rematch.

**Awakened Dragon stages**

1. **Crystal Aegis:** shielded by the crystals, which also shoot at you
2. **Voidstorm:** rifts pull you in and break the island
3. **Cataclysm:** some crystals return and meteors fall

**Citadel Compass:** a compass with four amethyst shards around it. Right-click shows the way to the next boss you have not beaten. Sneak and right-click shows the one after that.

## Config

`config/shatteredcitadels.json` appears after the first start. Edit it, then run `/citadels reload`.

| Setting | Default | Meaning |
|---|---|---|
| `bosses.healthMultiplier`, `bosses.damageMultiplier` | 1.0 | Difficulty for everything |
| `bosses.perBoss.<boss>.health` / `.damageMultiplier` | varies | Tune one boss |
| `bosses.healthPerExtraPlayer` | 0.5 | +50% health for each extra player at the start of the fight |
| `bosses.maxDamagePerHit` | 0.08 | Most a single hit can take. 1.0 = no limit |
| **`destruction.enabled`** | true | **false = bosses never break blocks** (good for servers) |
| `destruction.respectMobGriefing` | true | Also follow the `mobGriefing` game rule |
| `destruction.onlyInsideArena`, `arenaRadius` | true, 40 | Keep damage inside the citadel |
| `destruction.maxDepth`, `maxHardness`, `maxBlocksPerTick` | 5, 50, 160 | Limits for craters |
| `gate.scope` | `"world"` | `"team"` = every scoreboard team has its own progress |
| `gate.requiredBosses`, `requiredCount` | the four, 0 | Which bosses, and how many of them (0 = all) |
| `gate.extraBossEnabled`, `extraBossRequired` | true, false | The World Shatterer |
| `gate.finalBossMustBeLast` | false | true = the Monolith only wakes after the other three |
| `gate.lockEndUntilCleared` | true | Stronghold portals do not work until the bosses are dead |
| `portal.safetyRadius`, `ritualSeconds`, `snapToGroundWithin` | 5, 8, 16 | The End portal |
| `dragon.replaceVanillaDragon`, `onlyAfterGate`, `awakenRespawnedDragons` | true | When the Awakened Dragon appears |
| `dragon.health`, `shieldDamageTaken`, `minionsPerWave` | 800, 0.2, 4 | Its strength |

**Protected and destructible blocks:** bosses never break blocks in the tag `shatteredcitadels:protected_core` (the Warded blocks), chests and other blocks that store something, or bedrock. The rest of the arena can break. A data pack can add blocks to that tag.

The vanilla dragon's own habit of flying through blocks still follows the `mobGriefing` game rule, not `destruction.enabled`.

---

## Build the jar yourself

**On GitHub (nothing to install):** every push builds the mod. Open **Actions**, choose the newest run, and download **ShatteredCitadels-jar** at the bottom.

**On your computer:** install [JDK 25](https://adoptium.net/temurin/releases/?version=25), open a terminal in this folder and run:

| | Windows | macOS / Linux |
|---|---|---|
| Build | `gradlew.bat build` | `./gradlew build` |
| Start a test game | `gradlew.bat runClient` | `./gradlew runClient` |
| Automatic rule tests | `gradlew.bat runGameTest` | `./gradlew runGameTest` |
| Automatic play-through | `gradlew.bat runClientGameTest` | `./gradlew runClientGameTest` |

The jar is `build/libs/shatteredcitadels-1.0.0.jar`. Ignore the one ending in `-sources`.

## Using your own builds

Each citadel is four pieces of 32 x 32 blocks (up to 48 high): `nw`, `ne`, `sw` and `se`. They are in
`src/main/resources/data/shatteredcitadels/structure/<boss>/`.

1. In a Creative test world, run `/give @s structure_block`. Place it, set it to **Load**, enter `shatteredcitadels:bastion_colossus/nw` and press **LOAD** twice.
2. Change the build. **Keep these blocks**, or the citadel breaks:
   - the **jigsaw blocks** in the floor at the edges, which join the four pieces
   - the **Citadel Seal** in the `se` piece, which calls the boss
3. Use Warded blocks for parts that must survive, and normal blocks for parts that may break.
4. Set the structure block to **Save**, use the same name and size, and press **SAVE**.
5. Find the saved `.nbt` inside your world folder under `generated/shatteredcitadels/` and copy it over the old file.
6. Build the jar again and check with `/place structure shatteredcitadels:bastion_colossus`.

Layer 0 of a piece replaces the top layer of the ground. Leave out what lies outside the build (use structure void) so the land shows through.

The included arenas and textures are made by `tools/make_arenas.py` and `tools/make_models.py`. Running those again overwrites hand-made files.

To change where citadels appear, edit `data/shatteredcitadels/tags/worldgen/biome/has_structure/<boss>.json`. To change how often, edit `data/shatteredcitadels/worldgen/structure_set/citadels.json` (`spacing` and `separation`, in chunks).

## Project layout

```
build.gradle, gradle.properties, settings.gradle
.github/workflows/build.yml          builds the jar and plays the mod on every push
tools/                               generators for arenas, models and textures
src/main/java/dev/shatteredcitadels/
  ShatteredCitadels.java             entry point
  boss/                              the five bosses, their attacks, block destruction rules
  dragon/                            Awakened Dragon and how it replaces the vanilla one
  progress/                          saved kills, gate rules, boss death listener, portal ritual
  block/, item/, registry/           Citadel Seal, Warded blocks, compass
  config/, command/, mixin/
src/client/java/...                  models, animation, renderers
src/main/resources/
  assets/shatteredcitadels/          lang/en_us.json, textures, models, blockstates
  data/shatteredcitadels/structure/  20 .nbt arena pieces
  data/shatteredcitadels/worldgen/   structure, structure_set, template_pool, processor_list
  data/shatteredcitadels/loot_table/, recipe/, tags/
src/gametest/                        automatic tests
```

## Notes on 26.1.2

- **Only 26.1.x.** Minecraft 26.2 to 26.4 changed code this mod uses, so the jar does not load there.
- Minecraft is no longer obfuscated since 26.1. There is no `mappings` line in `build.gradle`, and dependencies use `implementation` instead of `modImplementation`.
- Java 25 is required, both to build and to play.
- `ResourceLocation` is now called `Identifier`, entities save through `ValueOutput` / `ValueInput`, and damage on the server goes through `hurtServer`.
- The dragon fight is now `EnderDragonFight` in `world.level.dimension.end` and is itself saved data.
- Health above 1024 is not possible in Minecraft. Stronger bosses take proportionally less damage instead.
- Mods that also replace the Ender Dragon or change End portals may conflict with this one.

## Problems?

| Problem | Reason |
|---|---|
| The seal does nothing | You are in Creative, or the difficulty is Peaceful |
| No citadels anywhere | The land was generated before the mod was installed. Travel to new land |
| "The End is sealed" | The bosses are not beaten yet, or set `gate.lockEndUntilCleared` to false |
| The normal dragon is there | The gate is not open yet. Check `/citadels status` |
| The game does not start | Fabric API is missing or made for another Minecraft version, or Java is older than 25 |

License: MIT
