# hexportation for NeoForge 26.3

**Unofficial port for Minecraft 26.3, NeoForge 26.3.0.98 through 26.3.0.102 and Java 25.** All credit for the original project goes to its original owners, authors and credited contributors. [Original project](https://github.com/kineticneticat/hexportation) · [Pinned source and original notices](https://github.com/kineticneticat/hexportation/tree/7c983e5e99102aae75a40d8d018b69abececd589)

Please do not open pull requests on this fork. Send proposed changes for the original project to its maintainers under their contribution rules. Report problems specific to the NeoForge 26.3 port in this fork’s issue tracker when enabled. See the original material below for its authors, artist, translation, and contributor credits and relative asset links. Recorded attribution: Unverified. Upstream credits kineticcat.

## Build the port

From the root of a local checkout of the `neoforge-26.3` branch, use JDK 25 and the Gradle wrapper in `port/`. Guide conversion also uses Python 3. The first build needs network access for the wrapper, plugins and ordinary Gradle dependencies.

Set `HEXPORT_MAVEN` to a Maven directory containing the exact paths and SHA-256 values in the [build-input lock](port/dependency-lock.json). Use the pinned Hex Casting JAR and POM and any additional files listed for this project. The historical HexPort-produced artifacts are currently available through the local build-input kit. A fresh checkout needs access to those exact files before it can build.

```sh
cd port
./gradlew "-PhexLocalMaven=${HEXPORT_MAVEN:?Set HEXPORT_MAVEN to the extracted maven directory}" :jar
```

In Windows PowerShell, run `cd port` followed by `.\gradlew.bat "-PhexLocalMaven=$env:HEXPORT_MAVEN" :jar`. The gameplay JAR appears in `port/build/libs/` relative to the repository root. Copy that JAR and its required mods into a fresh NeoForge 26.3.0.98 through 26.3.0.102 profile’s `mods/` directory.

### Required runtime dependencies

- Hex Casting `[1.0.0]`
- Kotlin for Forge `[6.4.0,)`
- MoreIotas `[0.1.2+26.3.1,)`

### Optional runtime integrations

No addon-specific optional loader dependencies are declared.

### Pinned local build and verification inputs

- `at.petrak.hexcasting:hexcasting:1.0.0+26.3.r34.e4eb6b46ee9b` (pinned-base)
- `org.hexcasting.addons.fixture:moreiotas:0.1.2+26.3.1.r34.b22010d34be5` (hexportation-runtime)

## Notices

Both pinned upstream loader descriptors declare MIT and credit kineticcat. The port keeps the MIT terms and the upstream credit. [Port provenance](port/PORT-SOURCE.json)


## Original upstream documentation

# Complex Hex

... is an addon for Hexcasting that adds item, fluid and energy transportation alongside basic filtering options. \
[wiki](https://complexhex.hexxy.media)

## features
Conduits that allow two positions & directions to be linked with an iota.
Items can be pulled/pushed from an inventory at either end, or the items can be dropped on the ground/picked up.
Fluids can be pulled/pushed to a tank, or the fluid can be placed in-world or collected.
Energy can be pulled/pushed to energy,, storage
Items & Fluids use the fapi inventory api and so should be compatible with most (sensible) mods
Energy uses the Tech Reborn api which is also compatible with most mods i think
Conduits also allow for peeking at the contents of a container at either end, and then dictating what items and how many of each should be removed.

## Build inputs from public sources

To prepare the locked dependencies from public sources, use the [Hex Casting bootstrap](https://github.com/Dustin-Wleczyk/HexMod/blob/neoforge-26.3/port/README.md#build-from-source) with this port and its producer checkouts. Pass its Maven directory to the documented wrapper command.
