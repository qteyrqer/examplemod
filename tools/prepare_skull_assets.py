"""Import the Wither Storm skull projectile assets from the modelling folder.

Source files (outside the mod source tree):

    ../models/Wither Storm Skull.geo.json   2 cube GeckoLib geometry, 64x64 texture space
    ../models/skull_fire_animated.png       64x2048 strip: 32 frames of 64x64, frametime 1

This script copies them into the GeckoLib 5 layout the mod loads:

    assets/witherstorm/geckolib/models/entity/wither_storm_skull.geo.json
    assets/witherstorm/geckolib/animations/entity/wither_storm_skull.animation.json
    assets/witherstorm/textures/entity/skull/storm_skull_<0..31>.png

Vanilla cannot play an animated texture that is not in a texture atlas, so - exactly like the
command block animation in ``tools/command_block_anim.py`` - the strip is baked into one PNG per
frame and ``StormSkullGeoModel`` walks the 32 frames once per tick (20 fps, matching frametime 1).

Usage:
    python tools/prepare_skull_assets.py [geo.json] [strip.png]
"""

from __future__ import annotations

import json
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSET_ROOT = ROOT / "src" / "main" / "resources" / "assets" / "witherstorm"
GEO_OUT = ASSET_ROOT / "geckolib" / "models" / "entity" / "wither_storm_skull.geo.json"
ANIM_OUT = ASSET_ROOT / "geckolib" / "animations" / "entity" / "wither_storm_skull.animation.json"
TEXTURE_DIR = ASSET_ROOT / "textures" / "entity" / "skull"

DEFAULT_GEO = ROOT.parent / "models" / "Wither Storm Skull.geo.json"
DEFAULT_STRIP = ROOT.parent / "models" / "skull_fire_animated.png"

GEOMETRY_ID = "geometry.wither_storm_skull"
FRAME_SIZE = 64
FRAME_COUNT = 32

ANIMATION_STUB = {
    "format_version": "1.8.0",
    "animations": {
        # The skull has no skeletal animation: its flames are the 32 frame texture flipbook.
        # The file only exists so GeoModel#getAnimationResource always resolves to a real resource.
        "animation.storm_skull.static": {
            "loop": True,
            "animation_length": 1.0,
            "bones": {},
        }
    },
}


def prepare_geometry(geo_path: Path) -> None:
    geometry = json.loads(geo_path.read_text(encoding="utf-8"))
    geometries = geometry.get("minecraft:geometry") or []
    if len(geometries) != 1:
        raise SystemExit(f"expected exactly one geometry in {geo_path}, found {len(geometries)}")

    description = geometries[0]["description"]
    description["identifier"] = GEOMETRY_ID
    # The projectile is rendered centred on the entity origin; keep the authored 64x64 texture space.
    description["texture_width"] = FRAME_SIZE
    description["texture_height"] = FRAME_SIZE

    bone_names = [bone["name"] for bone in geometries[0].get("bones", [])]
    duplicates = {name for name in bone_names if bone_names.count(name) > 1}
    if duplicates:
        raise SystemExit(f"duplicate bone names break GeckoLib: {sorted(duplicates)}")

    orient_skull_forward(geometries[0])
    centre_on_origin(geometries[0])

    GEO_OUT.parent.mkdir(parents=True, exist_ok=True)
    GEO_OUT.write_text(json.dumps(geometry, indent="\t") + "\n", encoding="utf-8")
    print(f"geometry  -> {GEO_OUT.relative_to(ROOT)} ({len(bone_names) + 1} bones)")


def centre_on_origin(geometry_definition: dict) -> None:
    """Drop the model half a block so it is centred on the entity origin.

    The export sits on y = 0..8 model units while the vanilla wither skull model is centred on its
    origin (-4..4). Moving every bone pivot and cube (origin *and* rotation pivot, so cube rotations keep
    working) down by 4 units makes the skull fly on the projectile's axis without any render-time
    translation, which keeps the renderer a plain DirectionalProjectileRenderer.
    """
    for bone in geometry_definition["bones"]:
        if bone.get("pivot") is not None:
            bone["pivot"][1] -= 4
        for cube in bone.get("cubes", []):
            cube["origin"][1] -= 4
            if cube.get("pivot") is not None:
                cube["pivot"][1] -= 4


def orient_skull_forward(geometry_definition: dict) -> None:
    """Rotate the export so the skull face leads and the fire plume trails.

    The Blockbench export looks down -Z (face) with the flames on +Z, while GeckoLib's
    ``DirectionalProjectileRenderer`` aims the *other* end along the projectile's motion, which put the
    fire in front. Wrapping the export in a root bone rotated 180 about Y swaps the two ends without
    touching any of the authored cubes or UVs. The geometry is symmetric about z = 0, so the rotation
    around the mid height pivot leaves it exactly in place.
    """
    bones = geometry_definition["bones"]
    top_level = [bone for bone in bones if not bone.get("parent")]
    if len(top_level) != 1:
        raise SystemExit(f"expected one top level bone, found {[b['name'] for b in top_level]}")

    flip = {"name": "storm_skull_orientation", "pivot": [0, 4, 0], "rotation": [0, 180, 0]}
    top_level[0]["parent"] = flip["name"]
    bones.insert(0, flip)


def prepare_animation() -> None:
    ANIM_OUT.parent.mkdir(parents=True, exist_ok=True)
    ANIM_OUT.write_text(json.dumps(ANIMATION_STUB, indent=2) + "\n", encoding="utf-8")
    print(f"animation -> {ANIM_OUT.relative_to(ROOT)}")


def prepare_frames(strip_path: Path) -> None:
    strip = Image.open(strip_path).convert("RGBA")
    if strip.width != FRAME_SIZE:
        raise SystemExit(f"{strip_path} must be {FRAME_SIZE}px wide, got {strip.width}")
    frames = strip.height // FRAME_SIZE
    if frames != FRAME_COUNT:
        raise SystemExit(f"{strip_path} holds {frames} frames, expected {FRAME_COUNT}")

    TEXTURE_DIR.mkdir(parents=True, exist_ok=True)
    for index in range(FRAME_COUNT):
        top = index * FRAME_SIZE
        frame = strip.crop((0, top, FRAME_SIZE, top + FRAME_SIZE))
        frame.save(TEXTURE_DIR / f"storm_skull_{index}.png")
    print(f"textures  -> {TEXTURE_DIR.relative_to(ROOT)}/storm_skull_0..{FRAME_COUNT - 1}.png")


def main() -> None:
    geo_path = Path(sys.argv[1]) if len(sys.argv) > 1 else DEFAULT_GEO
    strip_path = Path(sys.argv[2]) if len(sys.argv) > 2 else DEFAULT_STRIP
    for path in (geo_path, strip_path):
        if not path.is_file():
            raise SystemExit(f"missing input: {path}")

    prepare_geometry(geo_path)
    prepare_animation()
    prepare_frames(strip_path)


if __name__ == "__main__":
    main()
