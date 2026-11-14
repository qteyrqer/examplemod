"""Turn the authored Wither Storm texture into the blue "wither armour" variant.

The vanilla Wither does not tint its texture; it swaps to a hand painted steel-blue armour texture
whose palette is measured from `assets/minecraft/textures/entity/wither/wither_invulnerable.png`
(dark navy #2C4666 up to pale ice #9EC4F1, with white eyes). This script reproduces that look for the
Wither Storm UV layout:

* luminance of the source texture is remapped onto the vanilla armour ramp,
* high-contrast edges are darkened so the armour reads as plates,
* the warm Command Block core keeps its hue so it still shows through the armour,
* bright pixels (eyes / teeth) become near white so they glow like the vanilla wither's.

Usage: python tools/armorize_texture.py
"""

from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
TEXTURE_DIR = ROOT / "src" / "main" / "resources" / "assets" / "witherstorm" / "textures" / "entity"
SOURCE = TEXTURE_DIR / "wither_storm.png"
TARGET = TEXTURE_DIR / "wither_storm_invulnerable.png"

# Sampled from the vanilla wither_invulnerable.png: (luminance, rgb)
RAMP = [
    (0, (26, 42, 66)),
    (45, (36, 60, 90)),
    (80, (43, 70, 103)),
    (110, (64, 98, 137)),
    (140, (86, 127, 176)),
    (175, (113, 152, 200)),
    (205, (158, 196, 241)),
    (235, (222, 238, 255)),
]

EYE = (26, 40, 62)  # face sockets read dark against the armour, like the vanilla wither's armoured skull


def luminance(r: int, g: int, b: int) -> float:
    return 0.299 * r + 0.587 * g + 0.114 * b


def ramp_color(lum: float) -> tuple[int, int, int]:
    for i in range(1, len(RAMP)):
        prev_lum, prev_rgb = RAMP[i - 1]
        next_lum, next_rgb = RAMP[i]
        if lum <= next_lum:
            t = 0.0 if next_lum == prev_lum else (lum - prev_lum) / (next_lum - prev_lum)
            return tuple(int(prev_rgb[c] + (next_rgb[c] - prev_rgb[c]) * t) for c in range(3))
    return RAMP[-1][1]


def plate_noise(x: int, y: int, cell: int = 9) -> float:
    """Deterministic low frequency value noise used to vary the armour plates (-1..1)."""
    gx, gy = x // cell, y // cell
    fx, fy = (x % cell) / cell, (y % cell) / cell
    corners = []
    for dy in (0, 1):
        for dx in (0, 1):
            h = ((gx + dx) * 73856093) ^ ((gy + dy) * 19349663)
            corners.append(((h % 1000) / 500.0) - 1.0)
    top = corners[0] + (corners[1] - corners[0]) * fx
    bottom = corners[2] + (corners[3] - corners[2]) * fx
    return top + (bottom - top) * fy


def armourise(img: Image.Image) -> Image.Image:
    src = img.convert("RGBA")
    w, h = src.size
    pixels = src.load()
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    dst = out.load()

    lum_map = [[luminance(*pixels[x, y][:3]) for x in range(w)] for y in range(h)]

    # Normalise the authored shading to the full range so the armour gets real plate contrast.
    body_lums = [
        lum_map[y][x]
        for y in range(h)
        for x in range(w)
        if pixels[x, y][3] > 0
        and not (pixels[x, y][0] > pixels[x, y][2] + 18 and pixels[x, y][0] > 70)
        and lum_map[y][x] <= 205
    ]
    lo = min(body_lums) if body_lums else 0.0
    hi = max(body_lums) if body_lums else 255.0
    span = max(1.0, hi - lo)

    for y in range(h):
        for x in range(w):
            r, g, b, a = pixels[x, y]
            if a == 0:
                continue

            lum = lum_map[y][x]
            # Warm pixels are the command block core; keep them readable through the armour.
            warm = r > b + 18 and r > 70

            if lum > 205 and abs(r - b) < 45:
                color = EYE  # no pure white: keeps the face from reading as a grin
            elif warm:
                color = (
                    min(255, int(r * 1.05)),
                    min(255, int(g * 0.98)),
                    min(255, int(b * 0.85) + 25),
                )
            else:
                # Vanilla armour is painted steel blue, not a tint of near-black skin: lift the dark
                # source into the mid tones of the ramp so the plates read as metal.
                t01 = max(0.0, min(1.0, (lum - lo) / span))
                lifted = 122.0 + (t01 ** 0.8) * 128.0
                # Large scale plate shading plus darker seams, so the armour reads as plating.
                lifted += plate_noise(x, y) * 16.0
                if x % 9 == 0 or y % 9 == 0:
                    lifted -= 20.0
                elif x % 9 == 1 or y % 9 == 1:
                    lifted += 12.0
                color = ramp_color(lifted)

            # Plate outlines: darken pixels that sit on a strong luminance edge.
            gx = lum_map[y][min(x + 1, w - 1)] - lum_map[y][max(x - 1, 0)]
            gy = lum_map[min(y + 1, h - 1)][x] - lum_map[max(y - 1, 0)][x]
            if abs(gx) + abs(gy) > 46 and not warm and lum <= 205:
                color = tuple(int(c * 0.72) for c in color)

            dst[x, y] = (*color, a)

    return out


def main() -> None:
    if not SOURCE.exists():
        raise SystemExit(f"missing source texture: {SOURCE}")
    if TARGET.exists() and "--force" not in sys.argv:
        # The hand painted armour texture lives here; never clobber it silently.
        print(f"skip {TARGET.relative_to(ROOT)} (armour texture present, pass --force to overwrite)")
        return
    armourise(Image.open(SOURCE)).save(TARGET)
    print(f"wrote {TARGET.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
