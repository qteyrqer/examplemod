"""Bake the authored Command Block animation into whole-model texture variants.

The Command Block in the Wither Storm's chest is animated the same way vanilla's is: four 16x16 frames
of the nine buttons pulsing, played at frametime 10 with ``interpolate: true`` - a 40 tick loop. The
model export now ships that animation pre-painted into four complete 128x128 frames
(``models/phase0/cb_final.png``, 128 wide x 512 tall).

Vanilla cannot animate a texture that is not in a texture atlas, so - exactly like before - the loop is
baked into whole-model PNGs that ``WitherStormGeoModel`` cycles:

    wither_storm.png            frame 0 (the resting face)
    wither_storm_cb_0..15.png   16 interpolated frames over the 40 tick loop

``interpolate: true`` is reproduced by linearly blending the four keyframes, which is what the game does
for the real command block.

Usage: python tools/command_block_anim.py
"""

from __future__ import annotations

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
TEXTURE_DIR = ROOT / "src" / "main" / "resources" / "assets" / "witherstorm" / "textures" / "entity"
BASE = TEXTURE_DIR / "wither_storm.png"
# The modelling folder names the strip after its contents; older exports called it cb_final.png.
STRIP = ROOT.parent / "models" / "phase0" / "atlas_cbclean.png"
if not STRIP.exists():
    STRIP = ROOT.parent / "models" / "phase0" / "cb_final.png"

# The blue "wither armour" variant ships the same 4 frame command block loop painted into its own strip,
# so the chest keeps breathing while the storm materialises.
ARMOUR_BASE = TEXTURE_DIR / "wither_storm_invulnerable.png"
ARMOUR_STRIP = ROOT.parent / "models" / "phase0" / "wither_storm_invulnerable.png"

FRAME = 128
KEYFRAMES = 4
SAMPLES = 16


def load_frames(source: Path) -> list[Image.Image]:
    strip = Image.open(source).convert("RGBA")
    if strip.width != FRAME or strip.height != FRAME * KEYFRAMES:
        raise SystemExit(
            f"{source} should be {FRAME}x{FRAME * KEYFRAMES} ({KEYFRAMES} frames), "
            f"got {strip.width}x{strip.height}"
        )
    return [strip.crop((0, index * FRAME, FRAME, (index + 1) * FRAME)) for index in range(KEYFRAMES)]


def blend(frames: list[Image.Image], t: float) -> Image.Image:
    """Linear interpolation between the four keyframes, matching interpolate: true."""
    position = t % KEYFRAMES
    first = int(position) % KEYFRAMES
    second = (first + 1) % KEYFRAMES
    fraction = position - int(position)
    return Image.blend(frames[first], frames[second], fraction)


def bake(source: Path, base: Path, frame_prefix: str | None) -> None:
    """Write the resting frame as the base texture plus 16 interpolated variants."""
    frames = load_frames(source)
    for index in range(SAMPLES):
        name = f"{base.stem}_{index}.png" if frame_prefix is None else f"{frame_prefix}_{index}.png"
        blend(frames, index * KEYFRAMES / SAMPLES).save(TEXTURE_DIR / name)
    frames[0].save(base)
    print(f"{base.name}: {SAMPLES} frames from {source.name}")


def main() -> None:
    bake(STRIP, BASE, frame_prefix="wither_storm_cb")
    if ARMOUR_STRIP.exists():
        bake(ARMOUR_STRIP, ARMOUR_BASE, frame_prefix=None)


if __name__ == "__main__":
    main()
