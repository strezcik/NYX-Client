# Nyx

A clean, animated, black and white visual client for Minecraft 1.21.11 to 26.3 on Fabric. Nyx+ is the same client with cheats on top; servers ban for those.

## Build

Needs Java 25.

```
./gradlew build          # Nyx, build/libs/NyxClient-<version>.jar
./gradlew build -Pplus   # Nyx+, build/libs/NyxClientPlus-<version>.jar
./gradlew build -Pmc=26.2   # the same for an older Minecraft: 26.2, 26.1.2 (for all of 26.1) or 1.21.11
```

Put one of the two in your mods folder together with Fabric API.

## Where things are

- `src/main`: the client
- `src/plus`: what Nyx+ adds
- `ports`: what is different on older Minecraft versions. `src` is written for the newest one; each step replaces files and lines on the way down
- `src/gametest`, `src/plustest`: tests that play the game (`./gradlew runClientGameTest`)

## Languages

English, German, Turkish, Italian and Spanish. The texts are in `src/main/resources/assets/nyxclient/translations`, the ones only Nyx+ has in `src/plus/resources`. Each is looked up by its English text; `#` stands for any number.

## New version

Raise `version` in `gradle.properties`, build both for every Minecraft and make a release with the tag `v<version>`. Attach the jars as `NyxClient-<version>+<minecraft>.jar` and `NyxClientPlus-<version>+<minecraft>.jar`, with `26.3`, `26.2`, `26.1` and `1.21.11`. The launcher installs them the next time somebody presses Play.

## License

Copyright (C) 2026 strezcik. Nyx is free software under the [GNU General Public License v3.0](LICENSE): use, change and share it, as long as what you share stays open under the same license. It comes without any warranty.

The Inter and Lucide fonts keep their own licenses, which lie next to them. Not an official Minecraft product, not approved by or associated with Mojang or Microsoft.
