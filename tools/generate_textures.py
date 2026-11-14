"""Procedural texture generator for the Wither Storm mod.

Run:  python tools/generate_textures.py
Outputs into src/main/resources/assets/witherstorm/textures/entity/witherstorm/

The Wither Storm is rendered with a code built 128x128 UV layout (see WitherStormModel), so the
texture is painted directly on those regions instead of relying on hand drawn art. Replace the PNG
files with real artwork later - keep the same file names and sizes.
"""

from __future__ import annotations

import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
OUT_DIR = ROOT / "src" / "main" / "resources" / "assets" / "witherstorm" / "textures" / "entity"

BODY_DARK = (18, 14, 22)
BODY_MID = (30, 24, 36)
BODY_LIGHT = (46, 38, 54)
RIB = (12, 10, 16)
EYE_CORE = (214, 138, 255)
EYE_GLOW = (128, 60, 200)
CRACK = (92, 40, 132)


def noise_fill(img: Image.Image, box: tuple[int, int, int, int], rng: random.Random) -> None:
    x0, y0, x1, y1 = box
    px = img.load()
    for y in range(y0, y1):
        for x in range(x0, x1):
            r = rng.random()
            if r < 0.16:
                color = BODY_LIGHT
            elif r < 0.5:
                color = BODY_MID
            else:
                color = BODY_DARK
            px[x, y] = (*color, 255)


def draw_ribs(img: Image.Image, box: tuple[int, int, int, int]) -> None:
    x0, y0, x1, y1 = box
    px = img.load()
    for y in range(y0, y1):
        if (y - y0) % 4 == 0:
            for x in range(x0, x1):
                px[x, y] = (*RIB, 255)


def draw_eye(img: Image.Image, x: int, y: int, w: int, h: int) -> None:
    px = img.load()
    for j in range(h):
        for i in range(w):
            edge = i in (0, w - 1) or j in (0, h - 1)
            px[x + i, y + j] = (*(EYE_GLOW if edge else EYE_CORE), 255)


def draw_crack(img: Image.Image, rng: random.Random, x: int, y: int, length: int) -> None:
    px = img.load()
    width = img.width
    height = img.height
    for _ in range(length):
        if not (0 <= x < width and 0 <= y < height):
            break
        px[x, y] = (*CRACK, 255)
        x += rng.choice((-1, 0, 1))
        y += rng.choice((0, 1, 1))


def build_texture(seed: int = 7) -> Image.Image:
    rng = random.Random(seed)
    img = Image.new("RGBA", (128, 128), (*BODY_DARK, 255))

    # body cube (12x16x12 at 0,0) and its ribs
    noise_fill(img, (0, 0, 48, 28), rng)
    draw_ribs(img, (0, 0, 48, 28))

    # head cubes: 10x10x10 at (0,40) and two 8x8x8 reusing the same UV block
    noise_fill(img, (0, 40, 40, 60), rng)
    noise_fill(img, (0, 60, 32, 76), rng)

    # tentacles reuse the 3x20 column at (0,76)
    noise_fill(img, (0, 76, 6, 96), rng)

    # glowing eyes / maw
    draw_eye(img, 48, 40, 14, 5)
    draw_eye(img, 48, 46, 14, 5)
    draw_eye(img, 48, 52, 7, 3)
    draw_eye(img, 56, 52, 7, 3)

    # purple cracks spreading over the body
    for _ in range(10):
        draw_crack(img, rng, rng.randrange(0, 48), rng.randrange(0, 28), rng.randrange(6, 16))

    return img


def build_spawn_egg(size: int = 16) -> Image.Image:
    """Simple egg silhouette with purple speckles, matching the storm palette."""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    egg = (
        "................",
        "................",
        "......####......",
        ".....######.....",
        "....########....",
        "....########....",
        "...##########...",
        "...##########...",
        "...##########...",
        "...##########...",
        "....########....",
        "....########....",
        ".....######.....",
        "......####......",
        "................",
        "................",
    )
    base = (58, 42, 74, 255)
    shade = (38, 26, 50, 255)
    spots = (168, 96, 224, 255)
    for y, row in enumerate(egg):
        for x, char in enumerate(row):
            if char != "#":
                continue
            color = base if (x + y) % 5 else shade
            if (x * 7 + y * 3) % 11 == 0:
                color = spots
            px[x, y] = color
    return img


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    target = OUT_DIR / "wither_storm.png"
    if target.exists():
        # The real Blockbench texture lives here; never clobber it with the placeholder.
        print(f"skip {target.relative_to(ROOT)} (authored texture present)")
    else:
        texture = build_texture()
        texture.save(target)
        print(f"wrote placeholder {target.relative_to(ROOT)} ({texture.width}x{texture.height})")


    item_dir = ROOT / "src" / "main" / "resources" / "assets" / "witherstorm" / "textures" / "item"
    item_dir.mkdir(parents=True, exist_ok=True)
    egg_target = item_dir / "wither_storm_spawn_egg.png"
    build_spawn_egg().save(egg_target)
    print(f"wrote {egg_target}")


if __name__ == "__main__":
    main()
