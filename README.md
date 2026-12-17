# matrioshka_tweaks

MATRIOSHKA's own Forge mod (Minecraft 1.20.1, Forge 47.4.10). One jar, on the server and on clients.

## What it does

- **Collapse timer.** An Infinite Dimensions world (`infinity:generated_*`) collapses a set time after a player first enters it (5 minutes by default), whether or not anyone stays. The collapse is Infinite Dimensions' own Reset Charge erase, so the damage, the respawn kick and the datapack deletion are the mod's, not new code. The timer is kept in overworld saved data and counts overworld game ticks, so it pauses while the server is off.
- **Dimensional Anchor.** Placed within 5 blocks of an Infinite Dimensions portal, it binds to the world that portal leads to. While it pays 1,000,000 FE every tick, that world doesn't collapse. It takes FE from any face (no ports: power it directly, for example with Create: Overdrive Rotator Inputs on its faces), stores 2,000,000 FE, force-loads the 3x3 chunks around itself and puts those tickets back on every server start, and allows one active anchor per world. Use it to see its world, stored FE, status and time left. With Jade, looking at it shows a bar of the FE/t fed in over the last second against the 1,000,000 FE/t it needs (red while short, green once met), next to Jade's usual stored-energy bar. When an anchor stops paying, the world gets the same 5 minutes again before it collapses.
- **Chat warnings.** A player entering a world with no paying anchor, and everyone inside a world when its anchor stops paying, gets "This world is unstable. Collapse in 5 minutes." On a later entry it gives the exact time left, for example "Collapse in 3 minutes 41 seconds.". At 30 seconds left, everyone inside gets "The air shakes as the void approaches. This reality is crumbling." The texts are in `lang/en_us.json`.
- **Collapse sound.** From the crumbling warning, everyone in that world hears `matrioshka_tweaks:collapse` (`sounds/collapse.ogg`, 119 seconds, stereo, so it plays at full volume wherever they stand, on the Master volume slider). It stops for a player who leaves the world or respawns after dying, and for everyone inside if an anchor starts paying again before the collapse. Players who enter during the last 30 seconds get it too.
- **Ramping collapse damage.** Infinite Dimensions' own Reset Charge damage starts 10 seconds after the erase at 1 point per hit, goes to 2 points at 20 seconds, then stays there, so good armor can survive it until the mod sends survivors out about 3 minutes later. From 20 seconds on, this mod doubles each hit that lands (2, 4, 8, 16 ...) before armor, so everyone inside dies within a few seconds. It applies to every Reset Charge, and `collapse.rampDamage` turns it off.
- **Sculk Horde lag fix.** The three mixins from `sculkhordeunloadedfix` 1.0.0, unchanged: saved bee nest and node checks skip unloaded chunks instead of loading them. They apply only to Sculk Horde 1.20.1-0.12.7. Another version turns them off with a warning in the log, instead of stopping the server.
- **Scorched Guns raid-save crash fix.** Scorched Guns 0.5.5 writes every dimension's saved data to disk every 5 seconds from its raid manager. That save walks a plain HashMap, and when world generation on another thread adds an entry at the same moment, the server stops with a ConcurrentModificationException. A mixin drops that extra save; the raid data is already marked dirty, so the vanilla autosave and the save on shutdown keep it. It applies only to Scorched Guns 0.5.5; another version turns it off with a warning in the log.

There are no recipes here; MATRIOSHKA's KubeJS scripts gate the anchor.

## Config

`world/serverconfig/matrioshka_tweaks-server.toml`:

| Key | Default |
|---|---|
| `collapse.enabled` | `true` |
| `collapse.collapseDelayTicks` | `6000` |
| `collapse.anchorGraceTicks` | `6000` |
| `collapse.crumbleWarningSeconds` | `30` |
| `collapse.dimensionPattern` | `infinity:generated_.*` |
| `collapse.deleteRegionFiles` | `false` |
| `collapse.rampDamage` | `true` |
| `anchor.costPerTick` | `1000000` |
| `anchor.bufferFE` | `2000000` |
| `anchor.bindRadius` | `5` |
| `anchor.chunkRadius` | `1` |

Worlds that already exist start their timer on their next entry after this mod is installed.

## Textures

The anchor faces the player who places it and has a `powered` blockstate (true while this tick was paid). Both states share `anchor_core_top.png` (top and bottom) and `anchor_core_side.png`. The front is `anchor_core_front.png` while unpowered and `anchor_core_front_powered.png` while powered; the powered front is a 4-frame animation, 4 ticks a frame (`anchor_core_front_powered.png.mcmeta`). Files are in `src/main/resources/assets/matrioshka_tweaks/textures/block/`.

## Building

`./gradlew build`, with JDK 17. The jar is `build/libs/matrioshka_tweaks-<version>.jar`. The only third-party mod jar the build uses is Jade 11.13.2+forge, compile-only from Modrinth's maven (version `LecuGude`, the same file the pack runs) for the anchor's Jade bar; the jar runs without Jade. Infinite Dimensions is called by reflection (checked against the live 2.7.3+1.20.1 jar), and `src/stubs/java` holds compile-only stand-ins for the Sculk Horde types the mixins name, left out of the jar.

GitHub Actions builds every push and keeps the jar as an artifact, with its size and SHA-256 in the run summary. Pushing a tag `v<mod_version>` also publishes a release with the jar.
