# MornYi's Wither Storm

A NeoForge mod for Minecraft 26.3 that recreates the Wither Storm from *Minecraft: Story Mode* as a
survival challenge boss.

> Status: **M0 / M1 complete** - project scaffold, storm entity skeleton, phase table, boss bar,
> spawn egg and the `/witherstorm` command tree. Absorption, evolution, targeting, the Bowels
> dimension and the command block boss fight are implemented in later milestones.
## Requirements
🚧🚧🚧🚧devloping🚧🚧🚧
state: phase 0 done,now for the next phase 1
## Requirements

| Tool | Version |
|---|---|
| Minecraft | 26.3 |
| NeoForge | 26.3.0.101 |
| Java | 25 |
| Gradle | 9.2.1 (wrapper) |

**Gradle itself must run on Java 25.** If `JAVA_HOME` points at a newer JDK (for example Zulu 27),
Gradle 9.2.1 fails with `Unsupported class file major version 71`. Point `JAVA_HOME` at JDK 25 before
running the wrapper:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Zulu\zulu-25'
.\gradlew.bat build
```

## Development

```powershell
.\gradlew.bat build              # compile + jar into build/libs
.\gradlew.bat runClient          # dev client
.\gradlew.bat runServer --nogui  # dedicated server (accept eula in run/eula.txt first)
.\gradlew.bat runClientData      # data generation into src/generated/resources
```

### Headless self test

`StormSelftest` verifies the entity, the phase table and damage routing without a client. It runs as
`/witherstorm selftest` in game, or automatically at server start:

```powershell
.\gradlew.bat runServer -PwitherstormSelftest=true
```

Look for `[selftest] result: PASS` in the log; the server halts afterwards.

## Summoning

Build the same T shape as the vanilla Wither, but put a **Command Block** in the middle of the base row:

```
  ^ ^ ^      wither skeleton skulls
  # C #      soul sand / soul soil, C = Command Block
    #        soul sand / soul soil
```

Placing the last skull consumes the whole structure, plays the wither spawn sound and spawns the
Wither Storm. Air is required either side of the bottom block, exactly like the vanilla ritual, and
nothing happens on Peaceful. The vanilla structure (soul sand in every slot) still summons a normal
Wither.

`/witherstorm summon` remains available for operators and testing.

## Commands

| Command | Description |
|---|---|
| `/witherstorm summon [pos]` | Spawn a Wither Storm at phase 0 |
| `/witherstorm phase <0-750>` | Set the phase of nearby storms (code = `major * 100 + hundredths`, so `5.25 -> 525`) |
| `/witherstorm kill` | Remove nearby storms |
| `/witherstorm info` | Print UUID, phase, mass and health of nearby storms |
| `/witherstorm selftest` | Run the headless assertions |

## Configuration

* `config/witherstorm-local.toml` - common tuning (absorption budget, evolution rate, tractor beam range, ...)
* `config/witherstorm-client.toml` - client rendering options
* `saves/<world>/serverconfig/witherstorm-synced.toml` - per world settings

The evolution speed is a real attribute (`witherstorm:evolution_rate`, default `1.0`), so it can be
changed in game with `/attribute`.

## Project layout

```
src/main/java/com/example/witherstorm
├─ WitherStormMod.java        common entry point, registries, configs
├─ WitherStormClient.java     client entry point (renderers, layer definitions)
├─ command/                   /witherstorm command tree
├─ config/                    local / synced / client config specs
├─ entity/WitherStormEntity   synced phase + mass, flying AI, skull attacks, boss bar
├─ registry/                  entities, attributes, items
├─ storm/StormPhase           phase table (health, scale, tractor beams, mass thresholds)
├─ storm/StormSelftest        headless assertions
└─ client/render/             code built model, render state and renderer

tools/generate_textures.py    procedural texture generator (Pillow)
```

## GeckoLib model and animations

![Wither Storm phase 0 in game](docs/preview-phase0.png)

The phase 0 model and its animations come from a Blockbench GeckoLib export and are loaded through
**GeckoLib 5.5.7** (the version that supports Minecraft 26.3). Asset layout:

```
assets/witherstorm/geckolib/models/entity/wither_storm.geo.json          geometry
assets/witherstorm/geckolib/animations/entity/wither_storm.animation.json animations
assets/witherstorm/textures/entity/wither_storm.png                      128x128 texture
```

The Blockbench export repeats bone names (one bone per cube, e.g. `commandBlock` appears 74 times).
GeckoLib keys bones by name, so the export is normalised before use:

```powershell
python tools/prepare_geckolib_assets.py [geo.json] [animation.json]
```

That script makes every bone name unique while keeping the parent chain intact, rewrites the
identifier to `geometry.wither_storm`, and copies both files into the layout above. Re-run it after
every re-export from Blockbench.

Animations are wired in [`WitherStormEntity`](src/main/java/com/example/witherstorm/entity/WitherStormEntity.java):

| Controller | Animations |
|---|---|
| `movement` | `animation.idle`, `animation.move`, `animation.death` (when dying) |
| `action` (triggered) | `animation.attack` (skull volley), `animation.roar` (reaching phase 4), `animation.death` |

The authored model is about 1.57 blocks tall, so the renderer scales it by `StormPhase.MODEL_SCALE`
(currently `2.2`, roughly 3.45 blocks - the vanilla Wither is 3.5). Per-phase growth is applied on top
of that through `LivingEntityRenderState.scale`, driven by `StormPhase.scale()`. Phase 0's hitbox is
`StormPhase.BASE_WIDTH` x `BASE_HEIGHT` = 0.9 x 3.5, exactly the vanilla Wither's.

## Command Block

The command block embedded in the chest pulses: the model export ships the animation already painted
into four 128x128 frames (`models/phase0/cb_final.png`, a 128x512 strip), the same 4 frame,
`frametime: 10`, `interpolate: true` loop the vanilla command block uses.

![Four sampled frames of the button pulse](docs/preview-command-block.png)

Vanilla cannot animate a texture that is not in a texture atlas, so `tools/command_block_anim.py`
blends the four keyframes into 16 whole-model PNGs (`wither_storm_cb_<n>.png`) and writes frame 0 as
the resting `wither_storm.png`. `WitherStormGeoModel.getTextureResource` walks those 16 samples over
the 40 tick loop, so the chest block breathes smoothly instead of stepping once per keyframe.

The blue "wither armour" variant ships as its own 4 frame strip (`models/phase0/wither_storm_invulnerable.png`),
so it is baked exactly like the normal texture: `wither_storm_invulnerable.png` is frame 0 and
`wither_storm_invulnerable_0..15.png` are the interpolated loop. Regenerate everything after a model
re-export with:

```bash
python tools/prepare_geckolib_assets.py   # models/phase0 -> geckolib models + animations
                                          # (also strips the "uv [0,0], size 1x1" faces Blockbench
                                          #  writes for cubes with no UV assigned - they render as
                                          #  flat black quads over the command block)
python tools/command_block_anim.py        # cb_final.png -> base texture + 16 command block frames
python tools/energy_armor_texture.py      # vanilla wither_armor.png -> 128x128 swirl layer
python tools/armorize_texture.py --force  # optional: fallback blue armour from the base texture
```

## Combat AI

Phase 0 is a faithful vanilla Wither: **one hitbox for the whole body** (the three heads are visual
only, exactly like the vanilla Wither), invulnerability while materialising followed by the spawn
detonation, normal damage, and no separate head damage system. Per-head hitboxes and the head injury
mechanic only belong to the later Wither Storm phases, not to phase 0.

Stats are the vanilla Wither's: 300 health, 4 armour, 0.6 movement speed, 40 block follow range and
1 health point of regeneration per second. The storm still grows by **absorbing blocks** around it
(budgeted per scan, see `absorbBlockBudget` / `absorbScanInterval`); the mass it eats drives
`StormPhase.fromMass`, which raises the phase and with it health, size and eventually the tractor
beams.

The storm follows the vanilla Wither's combat loop:

* **Three heads, vanilla style.** The centre head follows the mob's look direction (`yHeadRot` /
  `getXRot()`), which the AI aims at its target and `LivingEntity` clamps to +-75 degrees from the body;
  the two side heads each have their own synced target id (`getHeadTarget(i)` / `setHeadTarget(i, id)`),
  re-target on their own 10-20 tick cadence, and fall back to the body direction when they have none.
  The side heads turn at the vanilla rates (10 degrees per tick yaw, 40 pitch) and keep their last
  pitch when they lose a target, exactly like `WitherBoss`. Skull volleys and head
  smoke leave the actual head bones: `getHeadPosition(i)` maps the authored pivots
  (0, 17.25, 2.75) / (-9, 15, 3.25) / (9, 17.25, 2.5) through the phase scale and body yaw.
* **Independent aiming.** Head yaw/pitch are computed on both sides from the synced ids (like the
  vanilla Wither), so no per-tick rotation packets are needed. `WitherStormGeoModel` captures the aim
  into a GeckoLib `DataTicket`, and the renderer rotates the `head1`/`head2`/`head3` bones on top of
  whatever the current animation did. GeckoLib models are authored Y-up (Bedrock) while vanilla's
  model space is Y-down, so the yaw and pitch signs are inverted when applied to the bones.
* **Skull volleys.** Each head fires from its own position; the centre head uses the ranged attack
  goal, side heads fire on their own timers (2-3 s). Only the main head has the vanilla 0.1% chance of
  firing the blue, block breaking skull.
* **Terrain destruction.** Being hurt arms a 20 tick block breaking burst around the storm, gated by
  `mobGriefing` through `EventHooks.canEntityGrief`.
* **Idle shots.** On normal/hard, heads that have gone 15+ ticks without a target fire at random
  points around the storm, exactly like the vanilla Wither.
* **Spawn sequence.** One third health on spawn, 220 ticks of invulnerability while healing 10 HP
  every 10 ticks, then the blast power 7 detonation. While materialising the storm swaps to the blue
  "wither armour" texture (solid for the first 140 ticks, then flickering every 5 ticks; the 4 frame
  command block loop is baked into that variant too, so the chest keeps pulsing) and grows
  from 75% to full size, exactly like the vanilla Wither. Like the vanilla Wither it is completely
  inert during that window: a priority 0 "do nothing" goal claims the move/jump/look flags, the chase
  logic in `aiStep` is skipped and `fireSkull` refuses to run, so it cannot move or attack.

![Materialising with the blue wither armour](docs/preview-spawn-armor.png)

* **Energy armour.** At or below half health the storm is "powered", so it gets the vanilla wither's
  `WitherArmorLayer` treatment: the model is re-rendered with a `RenderTypes.energySwirl` pass over
  `wither_storm_armor.png` (a 2x upscale of vanilla's `wither_armor.png`, see
  `tools/energy_armor_texture.py`), producing crackling energy plates that scroll across the body.
* **Undead traits.** `isInvertedHealAndHarm()` so instant health hurts it, immunity to every status
  effect, and the entity type is appended to the vanilla `#minecraft:undead` tag so Smite works.
* **Loot.** Drops a Nether Star with the extended lifetime, like the vanilla Wither.

![Three heads aiming at separate targets](docs/preview-head-aim.png)

## Absorbing terrain

The storm does not just delete terrain - like the Story Mode Wither Storm it **tears blocks out of the
ground and pulls them into the command block in its chest**, and it eats a lot of it:

* `absorbSurroundings` looks for destructible blocks within `2.0 + 2.0 * phase scale` blocks (capped by
  `tractorBeamRange`) and eats up to `absorbBlockBudget` blocks **per scan**, `absorbScanInterval` ticks
  apart. The defaults (64 blocks every 10 ticks) tear a crater in seconds; lower them for a slower boss.
* Samples are biased towards the ground (y spans `[-radius, radius/3]`) so a hovering storm keeps finding
  terrain instead of air.
* Every eaten block is replaced by a `storm_debris` entity (`StormDebrisEntity`): it pops out of the
  ground, spins, trails smoke, accelerates towards `getChestPosition()` and is consumed with a puff.
  The entity draws the original block through vanilla's moving-block pipeline, so dirt, stone, wood and
  everything else keep their real model, tint and lighting.
* Simultaneous debris is capped by `maxActiveBlockClusters` (default 48, `0` disables the effect). Once
  the cap is reached the storm keeps eating, it just stops spawning visible blocks.
* The debris drives itself and discards itself if the storm dies, is unloaded, or after 5 seconds, so
  nothing is ever left floating.

Eating also raises the storm's mass, which drives the phase table - the wider the crater, the faster it
evolves.

## Skull volleys

The heads no longer fire the vanilla wither skull sprite. `StormSkullEntity` extends the vanilla
`WitherSkull`, so damage, the wither effect, the impact explosion, the blue 0.1% block breaking
variant and the impact handling are unchanged, but it is drawn with the authored skull geometry and
an animated fire plume.

Its size is the vanilla wither skull's at every phase: the authored skull cube is 8 x 8 x 8 model
units (0.5 blocks, the same as vanilla's `SkullModel` head), the hitbox is the vanilla 0.3125, and
the model is centred on the entity origin so it flies on the projectile's axis. The flame plume the
model carries behind the skull is purely visual; it does not enlarge the hitbox.

The flames are the 32 frame, frametime 1 strip from the modelling folder. Vanilla cannot animate a
texture that is not in a texture atlas, so - exactly like the command block - the strip is baked into
one PNG per frame and `StormSkullGeoModel` swaps the texture once per tick (20 fps). Regenerate the
geometry, the animation stub and all 32 frames with:

```bash
python tools/prepare_skull_assets.py
```

A short flame (or soul flame, for the block breaking variant) particle trail is drawn client side on
top of the vanilla smoke trail.

## Assets

Entity and item textures are generated procedurally by `tools/generate_textures.py` so the repository
does not depend on binary art sources. Regenerate them with:

```powershell
python tools/generate_textures.py
```

The blue "wither armour" variant (`wither_storm_invulnerable.png`) is a hand painted texture supplied
with the model; it is the one used at runtime and `tools/armorize_texture.py` will not overwrite it
unless `--force` is passed. That script is only a fallback generator that remaps the authored
texture's luminance onto the steel-blue palette measured from the vanilla `wither_invulnerable.png`:

```powershell
python tools/armorize_texture.py [--force]
```

The current `wither_storm.png` is a **placeholder**: drop the real Blockbench texture (128x128) at the
same path to use the authored UV layout.

Real artwork can replace the PNGs later as long as the file names and sizes stay the same.

## Credits and licensing

The design is inspired by **Cracker's Wither Storm Mod** and the *Minecraft: Story Mode* boss, but all
code and assets in this repository are original. Cracker's mod is licensed All Rights Reserved, so no
code, models, textures, sounds or structure files are copied from it.

Template license: see [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt).
