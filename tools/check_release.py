#!/usr/bin/env python3
"""Run artifact regressions and an isolated Minecraft server check."""

from __future__ import annotations

import argparse
from pathlib import Path
import shutil
import subprocess
import urllib.request
import zipfile

from build_release import build_classpath

NEOFORGE = "21.1.268"
JUNIT = "1.11.4"
TEST_PACKAGE = "net/vit/jurassicreborn/releasetest"


def download(url: str, target: Path) -> None:
    with urllib.request.urlopen(url, timeout=60) as response, target.open("wb") as output:
        shutil.copyfileobj(response, output)


def run_logged(command: list[str], cwd: Path, log: Path, timeout: int) -> None:
    with log.open("w") as output:
        result = subprocess.run(command, cwd=cwd, stdout=output, stderr=subprocess.STDOUT, timeout=timeout)
    if result.returncode:
        print(log.read_text()[-12000:])
        raise RuntimeError(f"Command failed ({result.returncode}). Full log: {log}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--release-jar", type=Path, required=True)
    parser.add_argument("--source-jar", type=Path, required=True)
    parser.add_argument("--minecraft-dir", type=Path, default=Path.home() / ".minecraft")
    parser.add_argument("--work-dir", type=Path, required=True)
    parser.add_argument("--accept-eula", action="store_true", help="Accept https://www.minecraft.net/eula for the isolated test server")
    args = parser.parse_args()
    if not args.accept_eula:
        parser.error("The server check requires explicit --accept-eula approval.")

    root = Path(__file__).resolve().parents[1]
    work = args.work_dir.resolve()
    work.mkdir(parents=True, exist_ok=True)
    release = args.release_jar.resolve()
    original = args.source_jar.resolve()
    mc = args.minecraft_dir.resolve()
    classpath = build_classpath(mc, original)
    junit = work / "junit-console.jar"
    download(f"https://repo.maven.apache.org/maven2/org/junit/platform/junit-platform-console-standalone/{JUNIT}/junit-platform-console-standalone-{JUNIT}.jar", junit)

    # Plain codec checks use Mojang's mapped classes, without a running mod loader.
    mapped = mc / "libraries/net/minecraft/client/1.21.1-20240808.144430"
    unit_cp = ":".join(map(str, [
        release, mapped / "client-1.21.1-20240808.144430-srg.jar",
        mapped / "client-1.21.1-20240808.144430-extra.jar", *classpath, junit]))
    tests = work / "test-classes"
    tests.mkdir(exist_ok=True)
    sources = sorted((root / "src/test/java").rglob("*.java"))
    sources += sorted((root / "src/releaseTest/java").rglob("*.java"))
    run_logged(["javac", "-proc:none", "--release", "21", "-cp", unit_cp, "-d", str(tests), *map(str, sources)], root, work / "compile-tests.log", 60)
    run_logged(["java", f"-Djurassic.releaseJar={release}", f"-Djurassic.originalJar={original}", "-cp", f"{tests}:{unit_cp}",
                "org.junit.platform.console.ConsoleLauncher", "execute", "--scan-classpath=" + str(tests), "--details=tree"],
               root, work / "release-tests.log", 120)
    print((work / "release-tests.log").read_text())

    probe = work / "probe"
    probe.mkdir(exist_ok=True)
    probe_cp = ":".join(map(str, [release, *classpath]))
    probe_sources = sorted((root / "src/releaseTestMod/java").rglob("*.java"))
    run_logged(["javac", "-proc:none", "--release", "21", "-cp", probe_cp, "-d", str(probe), *map(str, probe_sources)],
               root, work / "compile-probe.log", 60)
    metadata = probe / "META-INF/neoforge.mods.toml"
    metadata.parent.mkdir(exist_ok=True)
    metadata.write_text('modLoader="javafml"\nloaderVersion="[4,)"\nlicense="MIT"\n[[mods]]\nmodId="jurassic_content_tests"\nversion="1.0.0"\ndisplayName="Jurassic release checks (test only)"\n')
    probe_jar = work / "jurassic-content-tests.jar"
    with zipfile.ZipFile(probe_jar, "w", zipfile.ZIP_DEFLATED) as jar:
        for path in sorted(probe.rglob("*")):
            if path.is_file():
                jar.write(path, path.relative_to(probe).as_posix())

    installer = work / "neoforge-installer.jar"
    download(f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{NEOFORGE}/neoforge-{NEOFORGE}-installer.jar", installer)
    server = work / "server"
    server.mkdir(exist_ok=True)
    run_logged(["java", "-jar", str(installer), "--installServer", str(server)], work, work / "server-install.log", 600)
    mods = server / "mods"
    mods.mkdir(exist_ok=True)
    instance_mods = mc / "instances/jurassic-tacz/mods"
    for path in sorted(instance_mods.glob("*.jar")):
        if path.name.startswith(("jurassicreborn-", "sodium-")):
            continue
        shutil.copyfile(path, mods / path.name)
    shutil.copyfile(release, mods / release.name)
    shutil.copyfile(probe_jar, mods / probe_jar.name)
    (server / "eula.txt").write_text("eula=true\n")
    (server / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=0\nonline-mode=true\nenable-rcon=false\nenable-query=false\n"
        "level-name=validation-world\nlevel-type=minecraft:flat\ngenerate-structures=false\n"
        "view-distance=4\nsimulation-distance=4\nmax-tick-time=120000\nspawn-protection=0\n")
    server_args = server / f"libraries/net/neoforged/neoforge/{NEOFORGE}/unix_args.txt"
    run_logged(["java", "-Xms1G", "-Xmx4G", "@" + str(server_args), "nogui"], server, work / "server-run.log", 360)
    log = (work / "server-run.log").read_text()
    if "JR_FULL_SERVER_CHECKS_OK tests=5 blueprints=7 loot_rolls=20" not in log:
        print(log[-16000:])
        raise RuntimeError(f"Functional server checks did not finish. Full log: {work / 'server-run.log'}")
    for line in log.splitlines():
        if "JR_SERVER_CHECK" in line or "JR_FULL_SERVER_CHECKS" in line:
            print(line)
    print(f"Full release checks passed. Logs: {work}")


if __name__ == "__main__":
    main()
