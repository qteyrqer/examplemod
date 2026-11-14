"""Give the Wither Storm's Command Block the vanilla command block animation.

The vanilla command block front is a 16x64 strip: four 16x16 frames of the nine buttons pulsing, played
at frametime 10 with ``interpolate: true``. Our model's command block face is also 16x16 and its nine
buttons sit on the same relative grid, so the frames can be copied straight in.

This script bakes the vanilla animation into whole-model texture variants (with the interpolation
baked in, because texture swapping cannot blend), which ``WitherStormGeoModel.getTextureResource``
cycles - so the chest block breathes exactly like the real command block.

Usage: python tools/command_block_anim.py
"""

from __future__ import annotations

import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
TEXTURE_DIR = ROOT / "src" / "main" / "resources" / "assets" / "witherstorm" / "textures" / "entity"
GEO = (ROOT / "src" / "main" / "resources" / "assets" / "witherstorm" / "geckolib"
       / "models" / "entity" / "wither_storm.geo.json")
VANILLA = ROOT / "tools" / "vanilla" / "command_block_front.png"

BASE = TEXTURE_DIR / "wither_storm.png"
ARMOUR = TEXTURE_DIR / "wither_storm_invulnerable.png"

# Vanilla: 4 frames, frametime 10, interpolate -> sample 16 steps over the 40 tick loop.
KEYFRAMES = 4
SAMPLES = 16
DOT_OFFSETS = [(x, y) for y in (6, 8, 10) for x in (6, 8, 10)]


def command_face() -> tuple[int, int] | None:
    """The 16x16 command block face that carries the nine buttons."""
    geo = json.loads(GEO.read_text(encoding="utf-8"))
    rects: set[tuple[int, int]] = set()
    for bone in geo["minecraft:geometry"][0]["bones"]:
        if not bone["name"].lower().startswith("commandblock"):
            continue
        for cube in bone.get("cubes", []):
            for face in cube.get("uv", {}).values():
                w, h = face["uv_size"]
                if abs(w) == 16 and abs(h) == 16 and 0 <= face["uv"][0] <= 112 and 0 <= face["uv"][1] <= 112:
                    rects.add((face["uv"][0], face["uv"][1]))

    px = Image.open(BASE).convert("RGBA").load()
    for fx, fy in sorted(rects):
        holes = sum(1 for x in range(16) for y in range(16) if px[fx + x, fy + y][3] < 20)
        if holes == 9:
            return fx, fy
    return None


def vanilla_frames() -> list[list[tuple[int, int, int]]]:
    """Nine button colours per vanilla frame."""
    strip = Image.open(VANILLA).convert("RGBA")
    frames = []
    for index in range(KEYFRAMES):
        frame = strip.crop((0, index * 16, 16, index * 16 + 16))
        px = frame.load()
        frames.append([px[x, y][:3] for x, y in DOT_OFFSETS])
    return frames


def sample(frames: list[list[tuple[int, int, int]]], t: float) -> list[tuple[int, int, int]]:
    """Linear interpolation between the vanilla keyframes, matching interpolate: true."""
    pos = (t % KEYFRAMES)
    a = int(pos) % KEYFRAMES
    b = (a + 1) % KEYFRAMES
    f = pos - int(pos)
    return [
        tuple(int(frames[a][i][c] + (frames[b][i][c] - frames[a][i][c]) * f) for c in range(3))
        for i in range(len(DOT_OFFSETS))
    ]


def paint(img: Image.Image, face: tuple[int, int], colours: list[tuple[int, int, int]]) -> None:
    px = img.load()
    fx, fy = face
    for (dx, dy), colour in zip(DOT_OFFSETS, colours):
        px[fx + dx, fy + dy] = (*colour, 255)


def main() -> None:
    face = command_face()
    if face is None:
        raise SystemExit("command block face with nine buttons not found")
    print(f"command block face at {face}")

    frames = vanilla_frames()
    base = Image.open(BASE).convert("RGBA")

    for index in range(SAMPLES):
        variant = base.copy()
        paint(variant, face, sample(frames, index * KEYFRAMES / SAMPLES))
        variant.save(TEXTURE_DIR / f"wither_storm_cb_{index}.png")

    # Keep the base texture consistent with frame 0, and stop the armour variant showing holes.
    paint(base, face, frames[0])
    base.save(BASE)
    if ARMOUR.exists():
        armour = Image.open(ARMOUR).convert("RGBA")
        paint(armour, face, frames[0])
        armour.save(ARMOUR)

    print(f"wrote {SAMPLES} command block frames")


if __name__ == "__main__":
    main()
