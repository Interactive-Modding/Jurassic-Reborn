"""Data repairs for the released Jurassic Reborn 1.4.2 jar.

``prepare_resources`` reads the original release jar, writes the repaired
resources below an output directory and returns the archive paths that must be
left out of the rebuilt jar because they are removed or replaced. Nothing is
written back to the source jar.
"""

from __future__ import annotations

import hashlib
import json
import re
import zipfile
from pathlib import Path

RELEASE_SHA512 = (
    "e88be952ee2c075e4d383282ed65a80b4306a14f77f7bec3e3c7e3a08f1aacc2"
    "198e7e8670e53d0445a358304418be8f5e97cbc6ed272637965544919fc46e96"
)

MOD_ID = "jurassicreborn"

# Obsolete active data of the block that was renamed to bug_farm.
OBSOLETE_BUG_CRATE_PATHS = (
    "data/jurassicreborn/recipe/bug_crate.json",
    "data/jurassicreborn/loot_table/blocks/bug_crate.json",
    "data/jurassicreborn/advancement/recipes/building_blocks/bug_crate.json",
)
# Canonical bug_farm data that must already exist and stays untouched.
BUG_FARM_PATHS = (
    "data/jurassicreborn/recipe/bug_farm.json",
    "data/jurassicreborn/loot_table/blocks/bug_farm.json",
    "data/jurassicreborn/advancement/recipes/building_blocks/bug_farm.json",
)

PAINTING_NAMES = (
    "ouranosaurus",
    "iguanodon",
    "pleuroceras",
    "hadrosaurus",
    "alvarezsaurus",
    "crassigyrinus",
    "segisaurus",
)
PAINTING_WIDTH = 6
PAINTING_HEIGHT = 4
PAINTING_TAGS = (
    "data/jurassicreborn/tags/painting_variant/blueprint_variants.json",
    "data/minecraft/tags/painting_variant/placeable.json",
)

CRYONICS_PATH = "data/jurassicreborn/loot_table/structure/visitor_centre/cryonics.json"
CRYONICS_ENTRY_COUNT = 91
STORAGE_ID = "DinoDNA"

_LEGACY_DNA_TAG = re.compile(
    r'\{DNA:\{Dinosaur:"([^"\\]*)",DNAQuality:(\d+),Genetics:"([^"\\]*)"\}\}'
)

PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


def _sha512(path: Path) -> str:
    digest = hashlib.sha512()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def _read(jar: zipfile.ZipFile, name: str) -> bytes:
    try:
        return jar.read(name)
    except KeyError:
        raise FileNotFoundError(f"release jar lacks required entry {name}") from None


def _read_json(jar: zipfile.ZipFile, name: str):
    return json.loads(_read(jar, name).decode("utf-8"))


def _write_json(output_dir: Path, name: str, value) -> None:
    target = output_dir / name
    target.parent.mkdir(parents=True, exist_ok=True)
    # The release files use two-space indentation and CRLF line endings.
    text = json.dumps(value, indent=2, ensure_ascii=False).replace("\n", "\r\n")
    with target.open("w", encoding="utf-8", newline="") as stream:
        stream.write(text + "\r\n")


def _check_bug_farm(jar: zipfile.ZipFile) -> None:
    for name in OBSOLETE_BUG_CRATE_PATHS:
        _read(jar, name)
    for name in BUG_FARM_PATHS:
        _read(jar, name)
    recipe = _read_json(jar, BUG_FARM_PATHS[0])
    if recipe["result"]["id"] != f"{MOD_ID}:bug_farm":
        raise ValueError(f"{BUG_FARM_PATHS[0]} does not craft {MOD_ID}:bug_farm")
    obsolete_recipe = _read_json(jar, OBSOLETE_BUG_CRATE_PATHS[0])
    if obsolete_recipe["result"]["id"] != f"{MOD_ID}:bug_crate":
        raise ValueError(f"{OBSOLETE_BUG_CRATE_PATHS[0]} does not craft {MOD_ID}:bug_crate")


def _write_painting_variants(jar: zipfile.ZipFile, output_dir: Path) -> None:
    names = set(jar.namelist())
    tags = {tag: set(_read_json(jar, tag)["values"]) for tag in PAINTING_TAGS}
    for painting in PAINTING_NAMES:
        variant_path = f"data/{MOD_ID}/painting_variant/{painting}.json"
        if variant_path in names:
            raise ValueError(f"release jar already contains {variant_path}")
        texture_path = f"assets/{MOD_ID}/textures/painting/{painting}.png"
        if not _read(jar, texture_path).startswith(PNG_SIGNATURE):
            raise ValueError(f"{texture_path} is not a PNG")
        for tag, values in tags.items():
            if f"{MOD_ID}:{painting}" not in values:
                raise ValueError(f"{tag} does not list {MOD_ID}:{painting}")
        _write_json(
            output_dir,
            variant_path,
            {
                "asset_id": f"{MOD_ID}:{painting}",
                "height": PAINTING_HEIGHT,
                "width": PAINTING_WIDTH,
            },
        )


def _migrate_cryonics(jar: zipfile.ZipFile, output_dir: Path) -> None:
    table = _read_json(jar, CRYONICS_PATH)
    migrated = 0
    for pool in table["pools"]:
        rolls = pool["rolls"]
        if set(rolls) != {"min", "max"}:
            raise ValueError(f"{CRYONICS_PATH} pool {pool['name']} has unexpected rolls {rolls}")
        pool["rolls"] = {"type": "minecraft:uniform", "min": rolls["min"], "max": rolls["max"]}
        for entry in pool["entries"]:
            functions = entry["functions"]
            if len(functions) != 1 or functions[0]["function"] != "minecraft:set_nbt":
                raise ValueError(f"{CRYONICS_PATH} entry {entry['name']} has unexpected functions {functions}")
            legacy = functions[0]
            if set(legacy) != {"function", "tag"}:
                raise ValueError(f"{CRYONICS_PATH} entry {entry['name']} has unexpected set_nbt keys {sorted(legacy)}")
            match = _LEGACY_DNA_TAG.fullmatch(legacy["tag"])
            if match is None:
                raise ValueError(f"{CRYONICS_PATH} entry {entry['name']} has unexpected tag {legacy['tag']}")
            dinosaur, quality, genetics = match.groups()
            functions[0] = {
                "function": "minecraft:set_custom_data",
                "tag": (
                    f'{{DNA:{{Dinosaur:"{dinosaur}",DNAQuality:{quality},'
                    f'Genetics:"{genetics}",StorageId:"{STORAGE_ID}"}}}}'
                ),
            }
            migrated += 1
    if migrated != CRYONICS_ENTRY_COUNT:
        raise ValueError(f"{CRYONICS_PATH} has {migrated} entries, expected {CRYONICS_ENTRY_COUNT}")
    _write_json(output_dir, CRYONICS_PATH, table)


def prepare_resources(source_jar: Path, output_dir: Path) -> set[str]:
    """Write repaired release resources to ``output_dir``.

    Returns the archive paths of ``source_jar`` that the rebuilt jar must omit:
    the obsolete bug_crate data and the cryonics loot table that is replaced by
    the written copy. New painting variants are written but have no original.
    """
    source_jar = Path(source_jar)
    output_dir = Path(output_dir)
    actual = _sha512(source_jar)
    if actual != RELEASE_SHA512:
        raise ValueError(f"{source_jar} is not jurassicreborn-1.4.2.jar (SHA-512 {actual})")
    with zipfile.ZipFile(source_jar) as jar:
        _check_bug_farm(jar)
        _write_painting_variants(jar, output_dir)
        _migrate_cryonics(jar, output_dir)
    return {*OBSOLETE_BUG_CRATE_PATHS, CRYONICS_PATH}
