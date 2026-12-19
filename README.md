# matrioshka_tweaks

MATRIOSHKA's own Forge mod (Minecraft 1.20.1, Forge 47.4.10). One jar, on the server and on clients.

## What it does

- **Collapse timer.** An Infinite Dimensions world (`infinity:generated_*`) gets 5 minutes (by default) when a player first enters it. That time counts down every second no anchor holds the world, whether or not anyone stays, and counts back up, to the same 5 minutes, every second one does. At zero the world collapses. The collapse is Infinite Dimensions' own Reset Charge erase, so the damage, the respawn kick and the datapack deletion are the mod's, not new code. The timer is kept in overworld saved data and counts overworld game ticks, so it pauses while the server is off.
- **Dimensional Anchor.** Placed within 5 blocks of an Infinite Dimensions portal, it binds to the world that portal leads to. It needs a steady 100,000 FE per tick. Its buffer holds 20 ticks' worth (2,000,000 FE) and empties every second, on the overworld's game-time second: a full buffer at that moment pays for the second, so only a feed at the full rate holds the world, and FE saved up from a slower feed doesn't count. Each paid second winds the world's timer up by a second (to its 5-minute cap); each unpaid second, it runs down. It takes FE from any face (no ports: power it directly, for example with Create: Overdrive Rotator Inputs on its faces), force-loads the 3x3 chunks around itself and puts those tickets back on every server start, and allows one active anchor per world. Its front lights while the last second was paid. A comparator reading it gives the world's time left: 15 at the full 5 minutes, 0 at none, and 1 to 14 in between (any time left gives at least 1), updated every second; an anchor that holds no world gives 0. Use it to see its world, the FE in its buffer this second, status and time left. With Jade, looking at it shows a bar of the FE/t fed in over the last second against the 100,000 FE/t it needs (red while short, green once met), next to Jade's usual stored-energy bar.
- **Chat warnings.** A player entering a world with no paying anchor gets "This world is unstable. Collapse in 5 minutes.", with the exact time left, for example "Collapse in 3 minutes 41 seconds.". Everyone inside gets the same message when its anchor stops paying, never when it starts, and at most once every 10 seconds, so flickering power doesn't spam chat. When 30 seconds are left, everyone inside gets "The air shakes as the void approaches. This reality is crumbling." once; it can come again only after the time has climbed back above 30 seconds. The texts are in `lang/en_us.json`.
- **Collapse sound.** From the crumbling warning, everyone in that world hears `matrioshka_tweaks:collapse` (`sounds/collapse.ogg`, 119 seconds, stereo, so it plays at full volume wherever they stand, on the Master volume slider). It stops for a player who leaves the world or respawns after dying, and for everyone inside once a paying anchor has wound the time back above 30 seconds. Players who enter during the last 30 seconds get it too.
- **Ramping collapse damage.** Infinite Dimensions' own Reset Charge damage starts 10 seconds after the erase at 1 point per hit, goes to 2 points at 20 seconds, then stays there, so good armor can survive it until the mod sends survivors out about 3 minutes later. From 20 seconds on, this mod doubles each hit that lands (2, 4, 8, 16 ...) before armor, so everyone inside dies within a few seconds. It applies to every Reset Charge, and `collapse.rampDamage` turns it off.
- **Collapse is for good.** Infinite Dimensions names a world only by its id (`infinity:generated_<n>`), which it works out from the text of the book thrown into a portal, so the same book always names the same world, and before this a collapsed world came back, fresh, from the same book after a restart. Now a collapsed world can't come back: its record is kept for good, a portal never opens to it (a book naming it points the portal there but leaves it closed), a portal key used on or thrown at such a portal is turned away unused before Infinite Dimensions can make the world again, and an anchor next to it stays idle. Players near the portal get "This world has collapsed. It can never be reopened.". If the world loads anyway (for example through `/warp`), it is erased again on the next start or as soon as a player enters it. A Reset Charge used by hand on a world that has been entered counts as a collapse too. `collapse.permanent` turns this off. Worlds that collapsed before 1.0.6 and were then dropped from the record at a restart aren't known, so their books still work.
- **A key for every opening.** Each time a portal to a collapsible world is given a book, or is closed and opened again, it needs a new portal key (Infinite Dimensions' `portalKey`, the pack's Unleashed Dimensional Pearl). Before, a book naming a world that already exists opened the portal at once with no key, and a closed portal to a world that exists opened by itself when something walked in or a key touched it, without using the key. Now only the key path opens it (right-clicking with the key or throwing it in, which uses the key up); a book gets "This portal has changed. Use a new key (Unleashed Dimensional Pearl) to open it.". The portal Infinite Dimensions makes on the far side for the way back still opens by itself, and portals to worlds that don't collapse are unchanged. `portal.keyOnEveryOpen` turns this off. Checked against Infinite Dimensions 2.7.3+1.20.1 (the live jar, SHA-256 53f5c566...); if an update renames a method, the log says so.
- **Sculk Horde lag fix.** The three mixins from `sculkhordeunloadedfix` 1.0.0, unchanged: saved bee nest and node checks skip unloaded chunks instead of loading them. They apply only to Sculk Horde 1.20.1-0.12.7. Another version turns them off with a warning in the log, instead of stopping the server.
- **Scorched Guns raid-save crash fix.** Scorched Guns 0.5.5 writes every dimension's saved data to disk every 5 seconds from its raid manager. That save walks a plain HashMap, and when world generation on another thread adds an entry at the same moment, the server stops with a ConcurrentModificationException. A mixin drops that extra save; the raid data is already marked dirty, so the vanilla autosave and the save on shutdown keep it. It applies only to Scorched Guns 0.5.5; another version turns it off with a warning in the log.

- **Create: Overdrive Fusion Reactor fuel.** A Fusion Reactor burns its burn rate (0 to 100) in mB of fuel every tick. A mixin scales that by `overdrive.fusionFuelMultiplier` (0.12 by default, so 12 mB a tick at burn rate 100 instead of 100); the power it makes doesn't change. Fluids drain in whole mB, so a fraction carries over to the next tick. A reactor that runs dry starts again as soon as its inputs hold a tick's fuel (before 1.0.8 one left dry for more than a few seconds never restarted until it was broken and placed again). The multiplier can change while the server runs. If an Overdrive update moves the fuel call, the log says so and reactors burn Overdrive's full rate. Checked against Create: Overdrive 3.0.3.

- **Ultimate Stone spill.** Ultimate Stone (`matrioshka:ultimate_block`) stays unbreakable, but while a player mines it or a Create Mechanical Drill turns against it, random items are flung out of the face being mined. Randomium picks every item (its `Randomium.getRandomItem`, the same pool Randomium ore drops from), so its `randomium:blacklist` tag, whitelist mode, `mod_blacklist` and dev-item filter all apply. The rate is mining speed times `spill.itemsPerSecondPerSpeed` (0.5) items a second, capped at `spill.maxItemsPerSecond` (60) per miner: about 0.5 a second by hand, 4 with a diamond pickaxe, 17 with netherite and Efficiency V and 24 with Haste II on top. A player's mining speed is their dig speed against deepslate (`spill.speedReferenceBlock`), so tool tier, Efficiency, Haste, Mining Fatigue, water and being off the ground count. A player counts as mining while they hold attack on the block in survival or adventure (where they may break blocks), within reach and looking at it; items come out of the face they hit. A drill's speed is its RPM times `spill.drillSpeedPerRpm` (0.03, the rate at which it breaks ordinary blocks, so 256 RPM is about a diamond pickaxe); its items burst out sideways past the drill head into the open blocks beside the drill, or out of another open face of the stone if the drill is boxed in. Drills on moving contraptions don't count (Create never aims them at unbreakable blocks). Spilled items despawn after 60 seconds (`spill.itemLifespanSeconds`, 0 for vanilla's 5 minutes) to keep item entities down. Without Randomium nothing spills; without Create only players spill. Checked against Randomium 1.20-1.32 and Create 6.0.8.

- **Liquid gas from open pipes.** MATRIOSHKA's KubeJS liquid gases have no block, so an open Create pipe end used to delete them. Now each fluid in `pipeGas.fluids` (liquid carbon, carbon monoxide, hydrogen, methane, nitrogen, oxygen, ozone and sulfur; not methohydrogen) turns into its Adpother gas of the same name as it leaves the open end: every `pipeGas.mbPerGasBlock` (16) mB is one gas block's worth, one Adpother gas unit, the light gas block a vacuum bag collects as one gas item. The gas is released the way Adpother releases gas from its own entity sources, through Adpother's own calls: first into moving gas entities at the open end, the rest into gas blocks around it, and not at all in a dimension that gas's Adpother config leaves out (as shipped, carbon only in the Nether, ozone only in the Overworld and sulfur only in the End; the liquid is still used up there). To keep lag down, one open end releases at most `pipeGas.maxGasBlocksPerSecond` (10) gas blocks a second (160 mB a second) and only takes that much liquid, so a faster pump backs up as it would into a nearly full tank instead of deleting the rest (a pump at 256 RPM pushes 2,560 mB a second). Adpother's own limits still apply on top: its cap on gas entities per chunk and the dissipation of gas above a chunk's critical amount. Under 16 mB left over at an open end waits for the next tick and isn't saved. Other fluids spill as Create normally does. Checked against Create 6.0.8 and Adpother 8.1.54.0.

There are no recipes here; MATRIOSHKA's KubeJS scripts gate the anchor.

## Config

`world/serverconfig/matrioshka_tweaks-server.toml`:

| Key | Default |
|---|---|
| `collapse.enabled` | `true` |
| `collapse.collapseDelayTicks` | `6000` |
| `collapse.crumbleWarningSeconds` | `30` |
| `collapse.dimensionPattern` | `infinity:generated_.*` |
| `collapse.deleteRegionFiles` | `false` |
| `collapse.rampDamage` | `true` |
| `collapse.permanent` | `true` |
| `portal.keyOnEveryOpen` | `true` |
| `anchor.fePerTick` | `100000` |
| `anchor.bindRadius` | `5` |
| `anchor.chunkRadius` | `1` |
| `overdrive.fusionFuelMultiplier` | `0.12` |
| `spill.enabled` | `true` |
| `spill.blocks` | `["matrioshka:ultimate_block"]` |
| `spill.itemsPerSecondPerSpeed` | `0.5` |
| `spill.maxItemsPerSecond` | `60.0` |
| `spill.speedReferenceBlock` | `minecraft:deepslate` |
| `spill.drillSpeedPerRpm` | `0.03` |
| `spill.itemLifespanSeconds` | `60` |
| `spill.launchSpeed` | `0.3` |
| `pipeGas.enabled` | `true` |
| `pipeGas.mbPerGasBlock` | `16` |
| `pipeGas.maxGasBlocksPerSecond` | `10.0` |
| `pipeGas.fluids` | `["matrioshka:carbon=adpother:carbon", ...]`, each `matrioshka:<gas>=adpother:<gas>` for the eight gases |

`collapseDelayTicks` is both the time a new world starts with and the most an anchor can wind it back up to. 1.0.3 renamed `anchor.costPerTick` to `anchor.fePerTick` (so the new default replaces an old 1,000,000) and dropped `anchor.bufferFE` and `collapse.anchorGraceTicks`; Forge drops the old keys from the file on the next start. Worlds whose timer started under 1.0.2 keep the time they had left.
Worlds that already exist start their timer on their next entry after this mod is installed.

## Textures

The anchor faces the player who places it and has a `powered` blockstate (true while this tick was paid). Both states share `anchor_core_top.png` (top and bottom) and `anchor_core_side.png`. The front is `anchor_core_front.png` while unpowered and `anchor_core_front_powered.png` while powered; the powered front is a 4-frame animation, 4 ticks a frame (`anchor_core_front_powered.png.mcmeta`). Files are in `src/main/resources/assets/matrioshka_tweaks/textures/block/`.

## Building

`./gradlew build`, with JDK 17. The jar is `build/libs/matrioshka_tweaks-<version>.jar`. The only third-party mod jar the build uses is Jade 11.13.2+forge, compile-only from Modrinth's maven (version `LecuGude`, the same file the pack runs) for the anchor's Jade bar; the jar runs without Jade. Infinite Dimensions is called by reflection (checked against the live 2.7.3+1.20.1 jar), and `src/stubs/java` holds compile-only stand-ins for the Sculk Horde, Create: Overdrive, Create, Randomium, Adpother and Infinite Dimensions types the code names, left out of the jar. Adpother is "All rights reserved", so its stand-in is only the signatures of the three methods called.

GitHub Actions builds every push and keeps the jar as an artifact, with its size and SHA-256 in the run summary. Pushing a tag `v<mod_version>` also publishes a release with the jar.
