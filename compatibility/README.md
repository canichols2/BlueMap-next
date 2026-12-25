# Loader compatibility builds

These are isolated Gradle projects because Minecraft loader plugins and mappings are not cross-version compatible. Each project compiles the shared BlueMap sources with the exact loader-era toolchain and platform adapter.

Current isolated profiles:

- `fabric-1.18.2`: Fabric Loom 1.3.9, Yarn 1.18.2, Java 17
- `forge-1.18.2`: ForgeGradle 5.1, official 1.18.2 mappings, Java 17

Run from the repository root:

```text
./gradlew compatibility1182
```

A profile is only considered supported when its exact `compileJava` task passes. The root matrix remains conservative until these isolated builds and the corresponding server smoke tests pass.
