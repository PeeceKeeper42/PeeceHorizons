# Local dependency jars

PeeceHorizons is compiled and tested against the exact jar files below. They are **not**
committed to git because Xaero's Minimap and Xaero's World Map are closed-source
(All Rights Reserved) and Distant Horizons is a large third-party mod.

Place these files in this directory (names must match `build.gradle`):

| File | Purpose |
|------|---------|
| `xaerominimap-fabric-26.2-26.6.2.jar` | Xaero's Minimap 26.6.2 for Minecraft 26.2 / Fabric |
| `xaeroworldmap-fabric-26.2-1.47.2.jar` | Xaero's World Map 1.47.2 for Minecraft 26.2 / Fabric |
| `xaerolib-fabric-26.2-1.8.5.jar` | XaeroLib 1.8.5, extracted from the Xaero jars (compile only) |
| `DistantHorizons-3.3.3-26.2-fabric-neoforge.jar` | Distant Horizons 3.3.3 for Minecraft 26.2 |

Get Xaero's jars from CurseForge/Modrinth and Distant Horizons from its official
release page. `xaerolib` is bundled inside both Xaero jars under `META-INF/jars/`;
extract it once for compilation.

Both test profiles load these three real mods from this folder:

- `runClient` (dev) uses `localRuntime`;
- `runClientProduction` uses `productionRuntimeMods` and the built, remapped mod jar.
