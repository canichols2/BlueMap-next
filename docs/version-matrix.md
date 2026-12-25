# Minecraft version matrix

The machine-readable source of truth is `gradle/minecraft-version-matrix.json`.

The root build currently compiles the modern profiles already present in the repository:

- Fabric 26.4
- Forge 26.1, 26.1.1, 26.1.2, 26.2, and 26.3
- NeoForge 26.4

The old-loader work now has isolated projects rather than dependency-string aliases:

- `compatibility/fabric-1.18.2`: Loom 1.3.9, Yarn 1.18.2, Gradle 8.5, Java 17
- `compatibility/forge-1.18.2`: ForgeGradle 5.1, official 1.18.2 mappings, Gradle 7.6.4, Java 17

Run `./gradlew compatibility1182` to execute both exact compile tasks. The profiles use the coherent upstream legacy source snapshot at `0b89c4a3d606a8e308c03a89c7c05997dca91dbb` and BlueMapAPI submodule commit `ec977113495dacd6f2e24239015f4b94b305fc52`, with Java 17. Both exact compile tasks now pass. The shared surface-preview contract is now present in the legacy source set. Platform adapters use reflection over the 1.18 generator height API and only operate on the active generator; they do not call chunk-loading or save APIs.

The remaining dependency-ordered work is:

1. Add an end-to-end HTTP smoke assertion to the 1.18.2 server fixtures.
2. Add isolated profiles for 1.19.4, 1.20.1, 1.20.2/NeoForge, 1.20.4, 1.21.1, 1.21.4, and current.
3. Mark each matrix row supported only after its exact compile and smoke test pass.

The 1.18.2 profiles now have a surface tile route and dedicated-server generator/no-write smoke coverage. Run `./gradlew runtimeSmoke1182` to verify both loaders; the smoke reports assert a live generator sample and unchanged region-file content.
