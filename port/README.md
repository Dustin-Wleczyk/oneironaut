# Build Oneironaut outside the aggregate

Use JDK 25, the executable wrapper, the independently provisioned Gradle and NeoForm cache and the locked S4 Maven root. The S3 base and the exact Hexal, MoreIotas and GeckoLib packages are verified by digest.

```sh
./gradlew :common:compileKotlin jar acceptanceJar --offline --console=plain \
  "-PhexLocalMaven=$S4_MAVEN" \
  "-PneoForge.neoFormRuntime.launcherManifestUrl=file://$GRADLE_USER_HOME/caches/neoformruntime/artifacts/minecraft_launcher_manifest.json"
```

The production archive is under `build/libs`. Common compiles the typed dimension and soulprint Iotas. NeoForge owns the ledger, fluids, callbacks and physical client setup. Online clean-cache verification remains open.

## Build inputs from public sources

To prepare the locked dependencies from public sources, use the [Hex Casting bootstrap](https://github.com/Dustin-Wleczyk/HexMod/blob/neoforge-26.3/port/README.md#build-from-source) with this port and its producer checkouts. Pass its Maven directory to the documented wrapper command.
