#!/usr/bin/env python3
"""Build a private repaired copy of the installed Jurassic Reborn 1.4.2 release.

The released jar is the base: every entry is streamed into the new jar
unchanged, except

* ``StorageDiscModelData.class``, recompiled from this repository's source with
  the three release IDs that the public source lacks,
* the archive paths that ``release_resources.prepare_resources`` asks to omit
  (their repaired replacements are generated and appended),
* ``META-INF/neoforge.mods.toml``, whose mod version gets a fork label.

Nothing is downloaded or installed. Every classpath file comes from the
Minecraft launcher directory. The input jar is hashed (SHA-512 pinned) and read
through one open handle; it is never modified. The output is written to a
temporary file next to the destination and moved into place atomically.

    python tools/build_release.py --output ~/builds/jurassicreborn-1.4.2+resourcefix.1.jar
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path, PurePosixPath

from release_resources import prepare_resources

RELEASE_SHA512 = (
    "e88be952ee2c075e4d383282ed65a80b4306a14f77f7bec3e3c7e3a08f1aacc2"
    "198e7e8670e53d0445a358304418be8f5e97cbc6ed272637965544919fc46e96"
)
MODS_TOML = "META-INF/neoforge.mods.toml"
MANIFEST = "META-INF/MANIFEST.MF"
RELEASE_VERSION = "1.4.2"
FORK_VERSION = "1.4.2+resourcefix.1"

MC_VERSION = "1.21.1"
NEOFORGE_VERSION = "21.1.268"
NEOFORM_VERSION = "1.21.1-20240808.144430"
VERSION_MANIFESTS = (MC_VERSION, f"neoforge-{NEOFORGE_VERSION}")
JAVA_RELEASE = 21

MODEL_DATA_PACKAGE = "net/vit/jurassicreborn/common/items/genetics"
MODEL_DATA_SOURCE = Path("src/main/java") / MODEL_DATA_PACKAGE / "StorageDiscModelData.java"
MODEL_DATA_CLASS = f"{MODEL_DATA_PACKAGE}/StorageDiscModelData.class"
# Release IDs that the public 1.3.43 source predates; the release class has them.
MISSING_MODEL_IDS = (("hadrosaurus", 47), ("pleuroceras", 111), ("ouranosaurus", 112))
EXPECTED_MODEL_COUNT = 155
MODEL_LOOP = "        for (Object2IntMap.Entry<String> entry : MODEL_IDS.object2IntEntrySet()) {"
MODEL_PUT = re.compile(r'MODEL_IDS\.put\("([^"]+)",\s*(\d+)\);')

LIBRARIES = Path("libraries")
CLIENT_DIR = LIBRARIES / "net/minecraft/client" / NEOFORM_VERSION
EXPLICIT_CLASSPATH = (
    LIBRARIES / f"net/neoforged/neoforge/{NEOFORGE_VERSION}/neoforge-{NEOFORGE_VERSION}-client.jar",
    LIBRARIES / f"net/neoforged/neoforge/{NEOFORGE_VERSION}/neoforge-{NEOFORGE_VERSION}-universal.jar",
    CLIENT_DIR / f"client-{NEOFORM_VERSION}-srg.jar",
    CLIENT_DIR / f"client-{NEOFORM_VERSION}-extra.jar",
)


class BuildError(Exception):
    pass


def digest_stream(handle, algorithm: str) -> str:
    digest = hashlib.new(algorithm)
    for chunk in iter(lambda: handle.read(1 << 20), b""):
        digest.update(chunk)
    return digest.hexdigest()


def sha(path: Path, algorithm: str) -> str:
    with path.open("rb") as handle:
        return digest_stream(handle, algorithm)


def library_applies(library: dict) -> bool:
    """Evaluate launcher OS rules for Linux x86-64."""
    rules = library.get("rules")
    if not rules:
        return True
    allowed = False
    for rule in rules:
        os_rule = rule.get("os")
        matches = True
        if os_rule:
            matches = os_rule.get("name", "linux") == "linux" and "arch" not in os_rule
        if matches:
            allowed = rule["action"] == "allow"
    return allowed


def manifest_libraries(minecraft_dir: Path) -> list[Path]:
    """Classpath libraries of the MC and NeoForge launcher manifests, hash-checked.

    NeoForge's manifest inherits MC's; a later group:artifact:classifier replaces an
    earlier one. Native-classifier jars are not compile-time dependencies.
    """
    chosen: dict[tuple[str, ...], Path] = {}
    for version in VERSION_MANIFESTS:
        manifest = minecraft_dir / "versions" / version / f"{version}.json"
        if not manifest.is_file():
            raise BuildError(f"missing launcher manifest {manifest}")
        for library in json.loads(manifest.read_text(encoding="utf-8"))["libraries"]:
            parts = library["name"].split(":")
            if (len(parts) > 3 and parts[3].startswith("natives")) or not library_applies(library):
                continue
            artifact = library["downloads"]["artifact"]
            path = minecraft_dir / "libraries" / artifact["path"]
            if not path.is_file():
                raise BuildError(f"library not installed: {path}")
            if sha(path, "sha1") != artifact["sha1"]:
                raise BuildError(f"library does not match launcher manifest: {path}")
            chosen[(parts[0], parts[1], *parts[3:])] = path
    return list(chosen.values())


def build_classpath(minecraft_dir: Path, source_jar: Path) -> list[Path]:
    explicit = [minecraft_dir / relative for relative in EXPLICIT_CLASSPATH]
    for path in explicit:
        if not path.is_file():
            raise BuildError(f"installed artifact missing: {path}")
    # Patched client classes first, then the release jar (Dinosaur), then libraries.
    return [*explicit, source_jar, *manifest_libraries(minecraft_dir)]


def find_javac() -> str:
    javac = shutil.which("javac")
    if javac is None:
        raise BuildError(f"javac {JAVA_RELEASE} not found on PATH")
    result = subprocess.run([javac, "-version"], capture_output=True, text=True, check=True)
    match = re.search(r"javac (\d+)", result.stdout + result.stderr)
    if match is None or int(match.group(1)) < JAVA_RELEASE:
        raise BuildError(f"javac {JAVA_RELEASE} or newer required, found: {(result.stdout + result.stderr).strip()}")
    return javac


def write_model_data_source(repo_root: Path, destination: Path) -> Path:
    """Copy the repo's StorageDiscModelData and add the release IDs it is missing."""
    source = repo_root / MODEL_DATA_SOURCE
    if not source.is_file():
        raise BuildError(f"missing source {source}")
    text = source.read_text(encoding="utf-8")
    if text.count(MODEL_LOOP) != 1:
        raise BuildError(f"expected exactly one model map loop in {source}")
    existing = dict(MODEL_PUT.findall(text))
    for name, model_id in MISSING_MODEL_IDS:
        if name in existing or str(model_id) in existing.values():
            raise BuildError(f"{source} already defines {name} or id {model_id}; refusing to add it twice")
    additions = "".join(f'        MODEL_IDS.put("{name}", {model_id});\n' for name, model_id in MISSING_MODEL_IDS)
    text = text.replace(MODEL_LOOP, additions + "\n" + MODEL_LOOP)
    entries = MODEL_PUT.findall(text)
    if len(entries) != EXPECTED_MODEL_COUNT or len({n for n, _ in entries}) != len(entries) or len({i for _, i in entries}) != len(entries):
        raise BuildError(f"model map must hold {EXPECTED_MODEL_COUNT} unique names and ids, found {len(entries)}")
    target = destination / MODEL_DATA_PACKAGE / "StorageDiscModelData.java"
    target.parent.mkdir(parents=True)
    target.write_text(text, encoding="utf-8")
    return target


def compile_model_data(repo_root: Path, source_jar: Path, minecraft_dir: Path, work: Path) -> Path:
    java = write_model_data_source(repo_root, work / "generatedsource")
    classes = work / "classes"
    classes.mkdir()
    classpath = os.pathsep.join(str(path) for path in build_classpath(minecraft_dir, source_jar))
    command = [
        find_javac(), "--release", str(JAVA_RELEASE), "-proc:none", "-encoding", "UTF-8",
        "-cp", classpath, "-d", str(classes), str(java),
    ]
    result = subprocess.run(command, capture_output=True, text=True)
    if result.returncode != 0:
        raise BuildError(f"javac failed:\n{result.stdout}{result.stderr}")
    produced = sorted(p.relative_to(classes).as_posix() for p in classes.rglob("*.class"))
    if produced != [MODEL_DATA_CLASS]:
        raise BuildError(f"expected only {MODEL_DATA_CLASS}, javac produced {produced}")
    return classes / MODEL_DATA_CLASS


def generated_files(output_dir: Path) -> dict[str, Path]:
    files: dict[str, Path] = {}
    for path in sorted(output_dir.rglob("*")):
        if path.is_symlink():
            raise BuildError(f"generated resource is a symlink: {path}")
        if path.is_file():
            files[path.relative_to(output_dir).as_posix()] = path
    return files


def label_mods_toml(data: bytes) -> bytes:
    original = f'version = "{RELEASE_VERSION}"'.encode()
    if data.count(original) != 1:
        raise BuildError(f"expected exactly one {original.decode()} in {MODS_TOML}")
    return data.replace(original, f'version = "{FORK_VERSION}"'.encode())


def new_info(name: str, date_time: tuple[int, ...]) -> zipfile.ZipInfo:
    info = zipfile.ZipInfo(name, date_time)
    info.compress_type = zipfile.ZIP_DEFLATED
    info.create_system = 3
    info.external_attr = (0o40755 << 16 | 0x10) if name.endswith("/") else 0o100644 << 16
    return info


def copy_info(original: zipfile.ZipInfo) -> zipfile.ZipInfo:
    info = zipfile.ZipInfo(original.filename, original.date_time)
    info.compress_type = original.compress_type
    info.create_system = original.create_system
    info.external_attr = original.external_attr
    info.comment = original.comment
    return info


def write_stream(out: zipfile.ZipFile, info: zipfile.ZipInfo, source, size: int) -> None:
    with out.open(info, "w", force_zip64=size >= zipfile.ZIP64_LIMIT) as target:
        shutil.copyfileobj(source, target, 1 << 20)


def write_jar(source_handle, out_handle, replaced_class: Path, generated: dict[str, Path], omit: set[str]) -> int:
    with zipfile.ZipFile(source_handle) as source, zipfile.ZipFile(out_handle, "w", allowZip64=True) as out:
        infos = source.infolist()
        names = {info.filename for info in infos}
        if MODEL_DATA_CLASS not in names or MODS_TOML not in names or MANIFEST not in names:
            raise BuildError("source jar lacks the class or metadata this build replaces")
        missing = omit - names
        if missing:
            raise BuildError(f"resources asked to omit paths absent from the release jar: {sorted(missing)}")
        protected = omit & {MODEL_DATA_CLASS, MODS_TOML, MANIFEST}
        clash = (generated.keys() & {MODEL_DATA_CLASS, MODS_TOML, MANIFEST}) | {n for n in generated if n in names and n not in omit}
        if protected or clash:
            raise BuildError(f"conflicting replacement paths: {sorted(protected | clash)}")

        written = 0
        stamp = source.getinfo(MODEL_DATA_CLASS).date_time
        for info in infos:
            name = info.filename
            if name in omit:
                continue
            new = copy_info(info)
            if name == MODEL_DATA_CLASS:
                with replaced_class.open("rb") as stream:
                    write_stream(out, new, stream, replaced_class.stat().st_size)
            elif name == MODS_TOML:
                out.writestr(new, label_mods_toml(source.read(info)))
            elif name.endswith("/"):
                out.writestr(new, b"")
            else:
                with source.open(info) as stream:
                    write_stream(out, new, stream, info.file_size)
            written += 1

        kept_dirs = {name for name in names - omit if name.endswith("/")}
        for name in sorted(generated):
            parents = [f"{parent}/" for parent in PurePosixPath(name).parents[::-1] if str(parent) != "."]
            for directory in parents:
                if directory not in kept_dirs:
                    kept_dirs.add(directory)
                    out.writestr(new_info(directory, stamp), b"")
                    written += 1
            with generated[name].open("rb") as stream:
                write_stream(out, new_info(name, stamp), stream, generated[name].stat().st_size)
            written += 1
        return written


def build(minecraft_dir: Path, source_jar: Path, output: Path, repo_root: Path) -> None:
    output = output.resolve()
    if output.suffix != ".jar":
        raise BuildError("--output must end in .jar")
    if output.exists() and output.samefile(source_jar):
        raise BuildError("--output must not be the release jar")
    if not output.parent.is_dir():
        raise BuildError(f"output directory does not exist: {output.parent}")

    with source_jar.open("rb") as source_handle:
        actual = digest_stream(source_handle, "sha512")
        if actual != RELEASE_SHA512:
            raise BuildError(f"{source_jar} is not the pinned jurassicreborn-1.4.2.jar (SHA-512 {actual})")
        source_handle.seek(0)

        with tempfile.TemporaryDirectory(prefix="jurassic-release-") as tmp:
            work = Path(tmp)
            replaced_class = compile_model_data(repo_root, source_jar, minecraft_dir, work)
            resources = work / "resources"
            resources.mkdir()
            omit = set(prepare_resources(source_jar, resources))
            generated = generated_files(resources)

            descriptor, partial = tempfile.mkstemp(dir=output.parent, prefix=output.name + ".", suffix=".tmp")
            try:
                with os.fdopen(descriptor, "w+b") as out_handle:
                    entries = write_jar(source_handle, out_handle, replaced_class, generated, omit)
                with zipfile.ZipFile(partial) as check:
                    bad = check.testzip()
                    if bad is not None or len(check.infolist()) != entries:
                        raise BuildError(f"rebuilt jar failed verification ({bad or 'entry count'})")
                os.chmod(partial, 0o644)
                os.replace(partial, output)
            except BaseException:
                Path(partial).unlink(missing_ok=True)
                raise
    print(f"wrote {output}: {entries} entries, {len(omit)} omitted, {len(generated)} generated resources, "
          f"1 recompiled class, version {FORK_VERSION}")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--minecraft-dir", type=Path, default=Path.home() / ".minecraft")
    parser.add_argument("--source-jar", type=Path,
                        help="released jar (default: <minecraft-dir>/instances/jurassic-tacz/mods/jurassicreborn-1.4.2.jar)")
    parser.add_argument("--output", type=Path, required=True,
                        help="rebuilt jar path; name it as a fork build, e.g. jurassicreborn-1.4.2+resourcefix.1.jar")
    args = parser.parse_args(argv)
    minecraft_dir = args.minecraft_dir.expanduser()
    source_jar = (args.source_jar or minecraft_dir / "instances/jurassic-tacz/mods/jurassicreborn-1.4.2.jar").expanduser()
    if not source_jar.is_file():
        print(f"error: release jar not found: {source_jar}", file=sys.stderr)
        return 1
    try:
        build(minecraft_dir, source_jar, args.output.expanduser(), Path(__file__).resolve().parent.parent)
    except BuildError as error:
        print(f"error: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
