# matrioshka_tweaks

MATRIOSHKA's own Forge mod (Minecraft 1.20.1, Forge 47.4.10). One jar, on the server and on clients.

## What it does

- **Collapse timer.** An Infinite Dimensions world (`infinity:generated_*`) collapses a set time after a player first enters it (5 minutes by default), whether or not anyone stays. The collapse is Infinite Dimensions' own Reset Charge erase, so the damage, the respawn kick and the datapack deletion are the mod's, not new code. The timer is kept in overworld saved data and counts overworld game ticks, so it pauses while the server is off.
- **Dimensional Anchor.** Placed within 5 blocks of an Infinite Dimensions portal, it binds to the world that portal leads to. While it pays 1,000,000 FE every tick, that world doesn't collapse. It takes FE from any face, stores 2,000,000 FE, force-loads the 3x3 chunks around itself and keeps them across restarts, and allows one active anchor per world. Use it to see its world, stored FE and status.
- **Sculk Horde lag fix.** The three mixins from `sculkhordeunloadedfix` 1.0.0, unchanged: saved bee nest and node checks skip unloaded chunks instead of loading them. They apply only to Sculk Horde 1.20.1-0.12.7. Another version turns them off with a warning in the log, instead of stopping the server.

There are no recipes here; MATRIOSHKA's KubeJS scripts gate the anchor.

## Config

`world/serverconfig/matrioshka_tweaks-server.toml`:

| Key | Default |
|---|---|
| `collapse.enabled` | `true` |
| `collapse.collapseDelayTicks` | `6000` |
| `collapse.anchorGraceTicks` | `200` |
| `collapse.warnAtSeconds` | `[60, 10]` |
| `collapse.dimensionPattern` | `infinity:generated_.*` |
| `collapse.deleteRegionFiles` | `false` |
| `anchor.costPerTick` | `1000000` |
| `anchor.bufferFE` | `2000000` |
| `anchor.bindRadius` | `5` |
| `anchor.chunkRadius` | `1` |

## Textures

The anchor has a `powered` blockstate (true while this tick was paid), with a model for each state. No texture files ship yet, so it shows the missing texture. Add `anchor_core.png` and `anchor_core_powered.png` under `src/main/resources/assets/matrioshka_tweaks/textures/block/`; no code change is needed.

## Building

`./gradlew build`, with JDK 17. The jar is `build/libs/matrioshka_tweaks-<version>.jar`. The build needs no third-party mod jars: Infinite Dimensions is called by reflection (checked against the live 2.7.3+1.20.1 jar), and `src/stubs/java` holds compile-only stand-ins for the Sculk Horde types the mixins name, left out of the jar.

GitHub Actions builds every push and keeps the jar as an artifact, with its size and SHA-256 in the run summary. Pushing a tag `v<mod_version>` also publishes a release with the jar.
