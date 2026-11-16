"""Import the Blockbench GeckoLib assets for the Wither Storm.

The Blockbench export repeats bone names (one bone per cube, e.g. ``commandBlock`` x74). GeckoLib keys
its bone map by name, so duplicated names collapse the hierarchy and break the model. This script
deduplicates names while preserving the parent chain, rewrites the identifier, and copies the result
into the resource pack layout expected by GeckoLib 5:

    assets/<ns>/geckolib/models/<path>.geo.json
    assets/<ns>/geckolib/animations/<path>.animation.json

Usage:
    python tools/prepare_geckolib_assets.py [geo.json] [animation.json]
"""

from __future__ import annotations

import json
import sys
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSET_ROOT = ROOT / "src" / "main" / "resources" / "assets" / "witherstorm" / "geckolib"
MODEL_OUT = ASSET_ROOT / "models" / "entity" / "wither_storm.geo.json"
ANIMATION_OUT = ASSET_ROOT / "animations" / "entity" / "wither_storm.animation.json"

DEFAULT_GEO = ROOT.parent / "models" / "phase0" / "wither_storm_final.geo.json"
DEFAULT_ANIMATION = ROOT.parent / "models" / "phase0" / "model.animation.json"


def dedupe_bones(bones: list[dict]) -> tuple[list[dict], dict[str, list[str]]]:
    counts: Counter[str] = Counter()
    last_seen: dict[str, str] = {}
    renamed: dict[str, list[str]] = {}

    for bone in bones:
        original = bone["name"]
        parent = bone.get("parent")
        if parent is not None and parent in last_seen:
            bone["parent"] = last_seen[parent]

        index = counts[original]
        counts[original] += 1
        unique = original if index == 0 else f"{original}_{index + 1}"
        bone["name"] = unique

        last_seen[original] = unique
        renamed.setdefault(original, []).append(unique)

    # Second pass for parents that were declared after their child.
    known = {bone["name"] for bone in bones}
    by_original = {original: names for original, names in renamed.items()}
    for bone in bones:
        parent = bone.get("parent")
        if parent is None or parent in known:
            continue
        candidates = by_original.get(parent)
        if candidates:
            bone["parent"] = candidates[-1]
    return bones, renamed


def strip_unassigned_faces(geometry_definition: dict) -> int:
    """Drop faces the exporter wrote without a texture region.

    Blockbench writes ``"uv": [0, 0], "uv_size": [1, 1]`` for every face of a cube that has no UV
    assigned. Those faces sample a single texel of the atlas and render as a flat, usually black quad -
    on the command block planes they sit exactly on top of the real face and hide it. The previous
    export simply omitted them, so removing them restores the intended look.
    """
    removed = 0
    for bone in geometry_definition.get("bones", []):
        for cube in bone.get("cubes", []):
            faces = cube.get("uv")
            if not faces:
                continue
            for name in [face for face, uv in faces.items()
                         if tuple(uv.get("uv", ())) == (0, 0)
                         and tuple(abs(v) for v in uv.get("uv_size", ())) == (1, 1)]:
                del faces[name]
                removed += 1
    return removed


def main(argv: list[str]) -> int:
    geo_path = Path(argv[1]) if len(argv) > 1 else DEFAULT_GEO
    animation_path = Path(argv[2]) if len(argv) > 2 else DEFAULT_ANIMATION

    if not geo_path.exists():
        print(f"missing geo file: {geo_path}")
        return 1
    if not animation_path.exists():
        print(f"missing animation file: {animation_path}")
        return 1

    geo = json.loads(geo_path.read_text(encoding="utf-8"))
    geometry = geo["minecraft:geometry"][0]
    geometry["description"]["identifier"] = "geometry.wither_storm"

    bones, renamed = dedupe_bones(geometry["bones"])
    stripped = strip_unassigned_faces(geometry)

    names = [bone["name"] for bone in bones]
    duplicates = [name for name, count in Counter(names).items() if count > 1]
    missing_parents = sorted({
        bone["parent"] for bone in bones
        if bone.get("parent") is not None and bone["parent"] not in set(names)
    })

    if duplicates:
        print(f"duplicate bone names remain: {duplicates}")
        return 1
    if missing_parents:
        print(f"unresolved parents: {missing_parents}")
        return 1

    MODEL_OUT.parent.mkdir(parents=True, exist_ok=True)
    ANIMATION_OUT.parent.mkdir(parents=True, exist_ok=True)
    MODEL_OUT.write_text(json.dumps(geo, indent=2), encoding="utf-8")
    ANIMATION_OUT.write_text(json.dumps(json.loads(animation_path.read_text(encoding="utf-8")), indent=2), encoding="utf-8")

    print(f"bones: {len(bones)} (was {len(set(renamed))} unique names, {sum(len(v) - 1 for v in renamed.values())} renamed)")
    print(f"cubes: {sum(len(bone.get('cubes', [])) for bone in bones)}")
    print(f"unassigned faces stripped: {stripped}")
    print(f"wrote {MODEL_OUT.relative_to(ROOT)}")
    print(f"wrote {ANIMATION_OUT.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
