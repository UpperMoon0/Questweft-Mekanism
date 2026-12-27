# Questweft Mekanism

![Project mark](mark.svg)

Build FTB Quests chapters around a working Mekanism factory. Require two smelting lanes at once, one billion FE of Induction Matrix capacity, or ten minutes of continuous fusion. The server reads the machine your team has been assigned.

**Development status** — 0.0.1 targets NeoForge 1.21.1. Pack acceptance is pending. Count completed operations in smelting, enriching and crushing factories. Other tasks measure live states or stock. Tank deliveries can satisfy stock thresholds but do not certify manufacture.


## Choosing targets

Use a **Quest Linker** on a team machine and check `/questweft links`. Craft it with a compass, copper ingot and redstone dust. Select **Primary link** for one endpoint or **All team links** to include multiple devices. Radius, area, dimension and FTB Chunks scopes support automatic team attribution. See the [scope guide](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/scopes.md) for ownership, aggregation and loaded chunk requirements. The operator command `bind` replaces all team links. Use `add` to preserve existing links.

## Installation

Install Questweft Mekanism, [Questweft](https://github.com/UpperMoon0/Questweft), Mekanism, FTB Quests, FTB Library, FTB Teams and Architectury API on both the client and server. For reactors and turbines, add the matching Mekanism Generators release on both sides. Choose matching Minecraft and loader builds.

| Target | Mekanism release | Status |
|---|---|---|
| Forge 1.12.2 | 9.8.3.390 | Source reviewed, adapter pending |
| Forge 1.16.5 | 10.1.2.457 | Source reviewed, adapter pending |
| Forge 1.20.1 | 10.4.16.80 | Source reviewed, adapter pending |
| NeoForge 1.21.1 | 10.7.20.86 | Build, 7 unit and binary checks, 4 machine GameTests passed |
| NeoForge 26.1.2 | none verified | Upstream development branch only |
| NeoForge 26.2 | none verified | Upstream development branch only |

The 1.21.1 build pins NeoForge 21.1.240, Questweft 0.0.1, FTB Quests 2101.1.42, Library 2101.1.41, Teams 2101.1.12 and Architectury 13.0.11. [Source evidence and compatibility notes](docs/UPSTREAM.md) cover all six targets.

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
