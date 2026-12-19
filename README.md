# Nyx

A clean, animated, black and white visual client for Minecraft 26.3 on Fabric. Nyx+ is the same client with cheats on top; servers ban for those.

## Build

Needs Java 25.

```
./gradlew build          # Nyx, build/libs/NyxClient-<version>.jar
./gradlew build -Pplus   # Nyx+, build/libs/NyxClientPlus-<version>.jar
```

Put one of the two in your mods folder together with Fabric API.

## Where things are

- `src/main`: the client
- `src/plus`: what Nyx+ adds
- `src/gametest`, `src/plustest`: tests that play the game (`./gradlew runClientGameTest`)

## License

Copyright (C) 2026 strezcik. Nyx is free software under the [GNU General Public License v3.0](LICENSE): use, change and share it, as long as what you share stays open under the same license. It comes without any warranty.

The Inter and Lucide fonts keep their own licenses, which lie next to them. Not an official Minecraft product, not approved by or associated with Mojang or Microsoft.
