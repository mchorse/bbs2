# Minecraft 1.12.2 port

## Status

The full Forge port compiles and packages successfully. `gradlew build` passed, including `compileJava`, Mixin annotation processing, `reobfJar`, and `sourcesJar`. All Java sources in `src/main/java` and `src/client/java` participate in the build. No feature source sets are excluded.

This is a compile-verified port, not an in-game-verified release. No Minecraft client was launched. Runtime testing remains with McHorse in IntelliJ.

The port includes:

- Forge lifecycle hooks, client/common proxies, content registration, entity data, commands, and networking.
- Native 1.12.2 entities, blocks, items, NBT, action playback, resource discovery, and translations.
- LWJGL 2 input, buffers, textures, sound, shaders, framebuffers, and native rendering adapters.
- Model, BOBJ, mob, item, block, structure, particle, and editor rendering paths.
- A detached camera entity, with FOV and roll hooks. Camera movement does not teleport or move the real player.
- Video capture, recording clocks, chunk baking waits, and integrated-server recording synchronization.
- Optional OptiFine integration for world shader programs, model vertex attributes, material textures, shader options and curves, and off-screen rendering.
- MixinBooter integration and generated SRG refmaps for 1.12.2 mixins.

Fabric, Sodium, Iris, Indium, and Distant Horizons are no longer dependencies. The supplied `twelve` projects are references, not required mods.

## Build setup

The workspace uses RetroFuturaGradle 2.0.6, Gradle 9.2.1, Forge 14.23.5.2847, and MCP stable 39.

Three Java versions serve different purposes:

- JDK 25 runs Gradle and RetroFuturaGradle.
- JDK 17 compiles the mod through Jabel, targeting Java 8 bytecode and APIs.
- JDK 8 compiles and runs Minecraft's development environment.

Jabel permits the retained modern Java syntax without requiring a modern Java runtime for the mod. JOML 1.10.5 and JNA 4.4.0 are embedded in the jar. JNA matches Minecraft 1.12.2's native library version.

`/bbs` uses native 1.12.2 `CommandBase` commands adapted from `wemppy-1122/1.12.2` (`80ac43c2a`, `src/forge/java/mchorse/bbs_mod/forge/BBSCommand.java`). This includes `model` and `set`, player selectors, relative coordinates, quoted film/state names, and native tab completion. The port retains its server-side morph updates, configuration revision updates, level-2 command permissions, and world-template structure saving. Only integrated-server `cheats` is available without level-2 permission. Brigadier is no longer used or bundled.

On this machine, use PowerShell:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.1.8-hotspot'
& .\gradlew.bat setupDecompWorkspace
& .\gradlew.bat build
```

For subsequent source changes:

```powershell
& .\gradlew.bat compileJava
```

`compileClientJava` was a Loom task. Forge compiles both source folders through `compileJava`.

Import the root Gradle project into IntelliJ and use JDK 25 as its Gradle JVM. Build through Gradle so Jabel runs. Select Java 17 syntax for the editor if IntelliJ infers Java 8 from the Minecraft toolchain. Use Java 8 for the Minecraft run configuration. Gradle can provision missing toolchains.

Generated Minecraft and Forge sources are in `build/rfg/minecraft-src/java`. The source archive is `build/rfg/mcp_patched_minecraft-sources.jar`.

Build outputs:

- `build/libs/bbs-2.3.1-1.12.2.jar`: reobfuscated mod for a normal Forge installation.
- `build/libs/bbs-2.3.1-1.12.2-dev.jar`: development jar with MCP names.
- `build/libs/bbs-2.3.1-1.12.2-sources.jar`: sources.

Older jars for other Minecraft versions can remain in `build/libs`; select the filename ending in `1.12.2.jar`.

## Runtime dependencies

Install Minecraft 1.12.2, Forge, and [MixinBooter 11.14 or newer](https://github.com/CleanroomMC/MixinBooter). MixinBooter is required and is not embedded in BBS. Gradle supplies it in the development environment.

BBS registers its mixin configurations in its Forge core plugin's `injectData` method, sorted immediately after MixinBooter. The plugin must load without MixinBooter's classes because Forge can discover BBS first. Implementing `IEarlyMixinLoader` here crashes during discovery when MixinBooter's jar is not yet on the classpath.

MixinBooter 11.14's manifest-only loading adds the development jar to Forge's reparseable coremod list. Forge then skips that jar during classpath discovery, without finding it in the mods folder. The core plugin keeps BBS visible to Forge in development runs and marks the release jar as containing a normal Forge mod.

OptiFine is optional. Integration targets the supplied `OptiFine_1.12.2_HD_U_G5.jar`. Use the original OptiFine release jar for a normal Forge installation. Other OptiFine versions and shader packs need separate runtime checks.

## OptiFine reference

The reference tasks use these sibling files by default:

- `../twelve/OptiFine_1.12.2_HD_U_G5.jar`
- `../twelve/simpledeobf-0.6.jar`

```powershell
& .\gradlew.bat decompileOptifineReference
```

Override their locations when necessary:

```powershell
& .\gradlew.bat decompileOptifineReference '-PoptifineJar=C:\references\OptiFine_1.12.2_HD_U_G5.jar' '-PsimpleDeobfJar=C:\references\simpledeobf-0.6.jar'
```

`prepareOptifineReference` applies OptiFine's xdelta patches against the unmodified 1.12.2 client jar and remaps with `notch-mcp.srg`. It runs simpledeobf on Java 8 because that tool uses a Java 8 internal XML class. Decompilation uses Java 17. See the [simpledeobf instructions](https://github.com/octarine-noise/simpledeobf/blob/master/README.md).

Outputs include:

- `build/optifine/OptiFine_1.12.2_HD_U_G5-mcp.jar`
- `build/optifine/sources/net/minecraft/client/renderer/EntityRenderer.java`
- `build/optifine/sources/net/optifine/shaders/Shaders.java`
- `build/optifine/sources/net/optifine/shaders/ShadersRender.java`
- `build/optifine/sources/net/optifine/shaders/SVertexBuilder.java`

The remapped jar is an inspection artifact, not a development launch jar. It retains OptiFine's original loader and Forge placeholder classes. A development loader and removal of those placeholders are required before using it for a development launch. It is not added to the compile/runtime classpath or bundled in BBS.

## Verification and limits

The packaged jar contains both Mixin configurations, their refmap and target classes, Forge metadata, format-3 pack metadata, and generated English/Russian `.lang` files. The unused Fabric metadata and access widener have been removed from the source tree. Every packaged class targets Java 8 or earlier.

Earlier temporary checks covered NBT, binary data, packets, direct buffers, asset discovery from folders/jars, and the Windows asset watcher. They passed and were removed. No tests or test-only dependencies remain in the project.

Compilation and annotation processing do not verify runtime Mixin injection or rendering. The main runtime checks are:

1. Client and dedicated-server startup with MixinBooter.
2. The editor, picking, forms, textures, structures, and resource reloads.
3. The same rendering paths with OptiFine G5, then with shader packs enabled, including shadow and material passes.
4. Camera FOV/roll, view restoration, morphs, first-person hands, and action playback.
5. Export dimensions, frame timing, audio/video capture, post-processing, and chunk availability.

The current integrated-server force-load step loads chunks around real players. It does not add a remote chunk subscription around a detached camera. Cameras beyond the player's loaded area therefore remain a known limitation. The detached camera must stay separate from player movement when this is extended.

World assets and resource names introduced after Minecraft 1.12.2 are not available automatically. Existing films or structures using those assets may need conversion.
