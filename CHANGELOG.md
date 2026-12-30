# Changelog

## 0.0.1 · Unreleased

- Added 22 [Forge 1.20.1 objectives](docs/COMPATIBILITY.md#forge-1201-workshop) for primary outputs, energy received, QIO, transporter deliveries, miner drops, slurry washing, pigment extraction and optional Generators readings.

- Added nine [Forge 1.16.5 generator readings](docs/COMPATIBILITY.md#forge-1165-generator-readings) and a [freight chapter](docs/evidence/1.16.5/README.md) for QIO movements, transporter deliveries and retained miner drops.

- Added [Digital Miner drops and recipe energy debits](neoforge-1.21.1/docs/miner-and-smelter.md) on NeoForge 1.21.1. Chemical choices exclude empty entries. Missing Generators tasks retain their saved settings.

- Added [QIO import, dispatch and transporter delivery](neoforge-1.21.1/docs/qio-route.md) on 1.21.1 and verified secondary output quantities on Forge 1.12.2.

- Included the quest book logo and MIT license in each runtime JAR. Builds resolve the matching Core 0.0.1 from the NsTut Maven repository by default. Forge 1.20.1 bundles MixinExtras Forge 0.4.1 for packs without Create.

- Added a [workshop chapter](examples/README.md) for each supported quest book format, with migration steps and team checks.

- Replaced forced SPS formation with a working coil and a block-built structure. Added boiler, evaporation, turbine, fission, fusion, matrix energy and QIO drive acceptance coverage.
- Added twelve transport network objectives across all ports, including pipe and tube throughput. Added frequency-aware energy and gas stock to 1.12.2.
- Added boiler stock and component counts, turbine components and intake, and explicit formation objectives.
- Extended verified item operations to compressing, injecting, purifying, metallurgic infusing, combining and sawing. Mekanism 10 adds painting and nucleosynthesis.

- SPS rates use the previous 20 completed ticks so sampling before or after the machine tick gives the same result.
- Added cumulative oxidizer production and crystallizer consumption. Linked verified item yields to the core item production task on all four targets.
- Added SPS-specific chemical orders and an endpoint identification task for Mekanism 10.
- Added rolling SPS chemical throughput, fission burn rate, damage and fuel and waste stocks, plus fusion temperatures and D-T stock on every supported Generators version.
- Added an example for crushing, enriching and smelting iron clumps.
- Added matrix equipment, transfer limit, charge, FE capacity and evaporation measurements across all four targets.
- Added three QIO measurements on Mekanism 10 and optional fusion and turbine tasks on Mekanism 9.
- Added a [per-version task matrix](docs/COMPATIBILITY.md).

- Prevented duplicate energy and chemical readings through shared Quantum Entangloporter frequencies and legacy transport networks.

- Added standalone processing alongside factory processing for the four supported Mekanism releases.
- Added Forge 1.16.5 QIO, boiler, evaporation, SPS, optional Generators and matrix FE measurements.
- Added Forge 1.12.2 active lane, boiler, evaporation and matrix capacity readings. Kept the previous installed lane task separate.
- Added a standalone smelting GameTest and checks for upstream method compatibility.

- Added NeoForge 1.21.1 snapshots for machine activity, parallel processing, installed upgrades, energy, chemical tanks, QIO and industrial multiblocks.
- Added completion counting for smelting, enriching and crushing factories with optional recipe, input and output filters.
- Prevented duplicate shared readings through multiple QIO endpoints or ports on one formed multiblock.
- Added optional Mekanism Generators measurements for reactor operation and turbine flow.
- Added a real factory GameTest fixture and measurement unit tests.
- Added team linking, detection scopes and shared measurement identity for NeoForge 1.21.1.
- Added experimental ports for Forge 1.12.2, 1.16.5 and 1.20.1. See the version guides for task differences.
