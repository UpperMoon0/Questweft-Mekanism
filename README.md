# Questweft Mekanism

<img src="project-icon.png" alt="Questweft Mekanism" width="96" align="right">

Build FTB Quests chapters around a working Mekanism factory. Require two smelting lanes at once, one billion FE of Induction Matrix capacity, or ten minutes of continuous fusion. The server reads the machine your team has been assigned.

**Development status** — See the [legacy guide](forge-1.12.2/README.md) for Forge 1.12.2, which uses joules, gas tanks and an iron-based linker recipe. The following setup and examples target NeoForge 1.21.1. Pack acceptance is pending. Count completed operations in standalone Energized Smelters, Crushers and Enrichment Chambers or in their factory equivalents. Use [chemical orders](docs/TASKS.md#chemical-orders) for oxidizer and crystallizer throughput. On Mekanism 10, track polonium consumption and antimatter production over the last 20 completed server ticks or set a cumulative quota for the SPS. On NeoForge 1.21.1 count [QIO imports, dispatch and transporter arrivals](neoforge-1.21.1/docs/qio-route.md) separately. Use the [miner and smelter examples](docs/TASKS.md#mining-and-energy-consumption) to count drops stored during mining and FE spent on machine recipes. Tank deliveries can satisfy stock thresholds but do not certify manufacture.


**0.0.1 development preview** · [Import a workshop chapter](examples/README.md) · [Core dependencies](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/compatibility.md) · [MIT license](LICENSE)

## Minecraft targets

See the [per-version task matrix](docs/COMPATIBILITY.md) before moving a quest between releases.

The main guide describes NeoForge 1.21.1. Use the matching loader build on both sides. These experimental ports have separate dependency pins and task lists. Test on a copy of your world.

- [Forge 1.12.2](forge-1.12.2/README.md)
- [Forge 1.16.5](forge-1.16.5/README.md)
- [Forge 1.20.1](forge-1.20.1/README.md)

On 1.12.2 and 1.16.5 craft the linker with iron, a compass and redstone. On newer targets use copper in place of iron. A team can use a primary link, several links or an area of loaded machines. Claim discovery uses FTB Utilities on 1.12.2 and FTB Chunks on later versions. The core item stock task can also read one online member or combine team inventories.

## Choosing targets on NeoForge 1.21.1

Use a **Quest Linker** on a team machine and check `/questweft links`. Craft it with a compass, copper ingot and redstone dust. Select **Primary link** for one endpoint or **All team links** to include multiple devices. Radius, area, dimension and FTB Chunks scopes support automatic team attribution. See the [scope guide](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/scopes.md) for ownership, aggregation and loaded chunk requirements. The operator command `bind` replaces all team links. Use `add` to preserve existing links.

## Installation

On NeoForge 1.21.1 install Questweft Mekanism, [Questweft](https://github.com/UpperMoon0/Questweft), Mekanism, FTB Quests, FTB Library, FTB Teams and Architectury API on both the client and server. For reactors and turbines, add the matching Mekanism Generators release on both sides. Choose matching Minecraft and loader builds.

| Target | Mekanism release | Status |
|---|---|---|
| Forge 1.12.2 | 9.8.3.390 | [Legacy measurements](forge-1.12.2/README.md), [matrix, gas and saw trial](docs/evidence/1.12.2/README.md) with and without Generators |
| Forge 1.16.5 | 10.1.2.457 | [Integrated structure checks](docs/DEVELOPMENT.md) and [dedicated freight, mining and reactor trials](docs/evidence/1.16.5/README.md) passed. Player-built networks remain unverified. |
| Forge 1.20.1 | 10.4.16.80 | [19 JUnit checks, 4 GameTests without Generators and 7 with it](docs/evidence/1.20.1/mekanism.md#operation-boundaries) |
| NeoForge 1.21.1 | 10.7.20.86 | [21 JVM checks, 16 GameTests without Generators and 19 with it](neoforge-1.21.1/docs/miner-and-smelter.md#verification) |
| NeoForge 26.1.2 | none verified | Upstream development branch only |

The 1.21.1 build pins NeoForge 21.1.240, Questweft 0.0.1, FTB Quests 2101.1.42, Library 2101.1.41, Teams 2101.1.12 and Architectury 13.0.11. [Source evidence and compatibility notes](docs/UPSTREAM.md) cover the upstream targets. See [recorded checks and remaining limits](docs/DEVELOPMENT.md#recorded-checks-by-version) and [field checks after migration](docs/TASKS.md#checking-fields-after-migration).

## First objective

1. Place an Induction Matrix with at least 1,000,000,000 FE of capacity. Confirm formation in Mekanism.
2. In the same dimension, an operator runs `/questweft bind Alex 12 64 30`, substituting the player and coordinates of a loaded matrix casing or port. Verify team authorization before binding. This establishes the primary link. Use the linker or `/questweft add Alex 13 64 30` for additional team links.
3. In the FTB Quests editor, add **Induction Matrix capacity (FE)**. Select minimum, threshold `1000000000`, duration `0` and leave the filter empty. The probe uses the server's FE conversion.
4. For several matrices, select **LINKED** and **SUM**. Two ports on the same matrix still contribute its capacity only once.
5. To remove the assignment run `/questweft unbind Alex`.

[Task reference](docs/TASKS.md) · [Example task fragments](examples/tasks.snbt) · [Developer guide](docs/DEVELOPMENT.md) · [Changelog](CHANGELOG.md)

## Troubleshooting

- **No progress** — Check the team, dimension and bound position. Keep the target loaded during the objective. A structural glass panel may lack the relevant block entity. Use a casing or port instead.
- **Timer restarted** — A break in continuous observation, including a chunk unload, can interrupt a streak. The server needs a participating player online to sample.
- **Missing reactor tasks** — Install the matching Generators module before opening the pack on either side.
- **Item count lower than expected** — A QIO item filter matches the default item components. Remove the filter to count all items.

[Report an issue](https://github.com/UpperMoon0/Questweft-Mekanism/issues) with the mod versions and task settings. Join the [NsTut Discord](https://discord.gg/4vD9WuT2As). Licensed under [MIT](LICENSE).

Measure connected cables, pipes, tubes and transporters or set sustained flow targets for a dedicated line. See the [transport guide](docs/TASKS.md#transport-objectives) for units and attribution limits.

## Build against Questweft Core

Normal builds use the matching `dev.nstut.questweft:questweft-<loader>-<minecraft>:0.0.1` binary from `https://nstut.cloud/maven`. Until publication, follow the [staging instructions](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/api.md). Replace the example file URL with the absolute path to your verified Maven stage. Install the runtime JAR for the same loader and game version on both sides.
