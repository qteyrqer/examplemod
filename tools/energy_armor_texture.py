"""Build the storm's energy armour texture from the vanilla wither's armour layer.

Vanilla's powered wither adds an `EnergySwirlLayer`: it re-renders the wither model with
`textures/entity/wither/wither_armor.png` (64x64) and a `RenderTypes.energySwirl` pass that scrolls the
UVs, which reads as crackling energy plates over the body.

The Wither Storm's model uses a 128x128 texture for roughly the same world size, so the vanilla 64x64
swirl is upscaled 2x (nearest, keeping the chunky pixel look) to sit on our UV layout with the same
apparent detail density.

Usage: python tools/energy_armor_texture.py
"""

from __future__ import annotations

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "tools" / "vanilla" / "wither_armor.png"
TARGET = (ROOT / "src" / "main" / "resources" / "assets" / "witherstorm" / "textures" / "entity"
          / "wither_storm_armor.png")

SCALE = 2


def main() -> None:
    vanilla = Image.open(SOURCE).convert("RGBA")
    armour = vanilla.resize((vanilla.width * SCALE, vanilla.height * SCALE), Image.NEAREST)
    armour.save(TARGET)
    print(f"wrote {TARGET.relative_to(ROOT)} ({armour.width}x{armour.height}) from {SOURCE.name}")


if __name__ == "__main__":
    main()
