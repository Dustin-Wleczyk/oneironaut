# oneironaut for NeoForge 26.3

**Unofficial port for Minecraft 26.3, NeoForge 26.3.0.98 and Java 25.** All credit for the original project goes to its original owners, authors and credited contributors. [Original project](https://github.com/beholderface/oneironaut) · [Pinned source and original notices](https://github.com/beholderface/oneironaut/tree/4f4e33437bca2a2095d6141bdb16321090a19e06)

Please do not open pull requests on this fork. Send proposed changes for the original project to its maintainers under their contribution rules. Report problems specific to the NeoForge 26.3 port in this fork’s issue tracker when enabled. See the original material below for its authors, artist, translation, and contributor credits and relative asset links. Recorded attribution: beholderface (2023)

## Build the port

From the root of a local checkout of the `neoforge-26.3` branch, use JDK 25 and the Gradle wrapper in `port/`. Guide conversion also uses Python 3. The first build needs network access for the wrapper, plugins and ordinary Gradle dependencies.

Set `HEXPORT_MAVEN` to a Maven directory containing the exact paths and SHA-256 values in the [build-input lock](port/dependency-lock.json). Use the pinned Hex Casting JAR and POM and any additional files listed for this project. The historical HexPort-produced artifacts are currently available through the local build-input kit. A fresh checkout needs access to those exact files before it can build.

```sh
cd port
./gradlew "-PhexLocalMaven=${HEXPORT_MAVEN:?Set HEXPORT_MAVEN to the extracted maven directory}" :jar
```

In Windows PowerShell, run `cd port` followed by `.\gradlew.bat "-PhexLocalMaven=$env:HEXPORT_MAVEN" :jar`. The gameplay JAR appears in `port/build/libs/` relative to the repository root. Copy that JAR and its required mods into a fresh NeoForge 26.3.0.98 profile’s `mods/` directory.

### Required runtime dependencies

- Hex Casting `[1.0.0]`
- Kotlin for Forge `[6.4.0,)`
- MoreIotas `[0.1.2+26.3.1,)`
- Hexal `[0.3.1+26.3.1,)`

### Optional runtime integrations

GeckoLib for additional animation support

### Pinned local build and verification inputs

- `at.petrak.hexcasting:hexcasting:1.0.0-dev.551b2deca384` (pinned-base)
- `maven.modrinth:geckolib:5.5.7` (oneironaut-runtime)
- `org.hexcasting.addons.fixture:hexal:0.3.1+26.3.1.sha256-4b28bcf1368030bc346324e34eea278f697d66ccd5cc9b406665cf9284085b41` (oneironaut-runtime)
- `org.hexcasting.addons.fixture:moreiotas:0.1.2+26.3.1.sha256-52003067f183ad87db2809d83c93c907884a0f52da301186330be7ccd622e7ef` (oneironaut-runtime)

## Notices

The original `credits.md` ships verbatim. The Cell and Media Gel models credit vanilla Minecraft. Their specific provenance and redistribution terms remain to be confirmed. Optional Create crushing is deferred. The pinned upstream source remains at the repository root. The NeoForge 26.3 implementation, build, and guide inputs live in `port/`. [Port provenance](port/PORT-SOURCE.json)


## Original upstream documentation

# Oneironaut

An addon for Hex Casting centered around exploration and use of the noosphere.
