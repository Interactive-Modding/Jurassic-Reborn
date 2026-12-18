# Jurassic-World-Reborn
Jurassic World Reborn port now targeting Minecraft 1.21.1 on NeoForge (previously 1.18/1.19.3/1.20.1)
If you're reading this, it's probably a good idea to not look more into the code as it is right now.

## Resource repair checks

Use Java 21 and the checked-in Gradle wrapper for the source build:

```sh
./gradlew build --no-daemon
```

The public source predates release 1.4.2. The release repair tool preserves that release's newer creatures and artwork.
It recompiles the storage-disc mapping, restores seven blueprint definitions, repairs cryonics DNA, and removes obsolete Bug Crate data.
The existing Bug Farm recipe, block, inventory, and drops remain unchanged.

The release tools target Linux x86-64 and use an existing licensed installation.
With Minecraft 1.21.1, NeoForge 21.1.268, and the original mods installed:

```sh
mkdir -p build/release
python3 tools/build_release.py --output build/release/jurassicreborn-1.4.2+resourcefix.1.jar
```

The tool checks the original release hash. It leaves the installed jar untouched.
If the original jar is in a backup directory, supply that file with `--source-jar` when building.
Generated jars contain upstream assets and stay private. Do not commit or publish them without permission.

The following check compiles all resource tests and starts an isolated server with Jurassic Reborn and TaCZ.
It verifies crafting, placement, the inventory menu, drops, all seven blueprints, and generated DNA loot.
The server uses a disposable world and binds only to `127.0.0.1`.
Use `--accept-eula` only after accepting the [Minecraft EULA](https://www.minecraft.net/eula):

```sh
python3 tools/check_release.py \
  --release-jar build/release/jurassicreborn-1.4.2+resourcefix.1.jar \
  --source-jar "$HOME/.minecraft/instances/jurassic-tacz/mods/jurassicreborn-1.4.2.jar" \
  --work-dir /tmp/jurassic-release-check \
  --accept-eula
```

The check keeps its logs in the selected work directory. It does not access launcher credentials or existing saves.
Keep these generated test directories outside the source checkout.
