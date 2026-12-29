# Questweft Mekanism for Forge 1.20.1

This development target uses Java 17, Forge 47.4.21, Mekanism 10.4.16.80, MixinExtras Forge 0.4.1 and Questweft 0.0.1. Install the [matching core and FTB dependencies](https://github.com/UpperMoon0/Questweft/tree/feat/initial-implementation/forge-1.20.1) on both sides.

Questweft Mekanism bundles MixinExtras Forge 0.4.1 via Forge Jar-in-Jar. Both client and server require MixinExtras Forge 0.4.1 or later. No separate installation is needed.

The optional Generators module uses the same version. Gas, infusion, pigment and slurry registries are separate in this release. Use an unambiguous chemical ID. The energy tasks display whole joules from FloatingLong and use Mekanism’s configured conversion for matrix FE capacity. Fractional joules are truncated.

Use the [scope guide](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/scopes.md) to select team links, dimension, area, radius or claims. Read the [task reference](../docs/TASKS.md) for units and supported operations.

Use `machine_processing` for [standalone operations](../docs/TASKS.md#machine-and-factory-completion-counts). Use `factory_processing` for their factory counterparts. Both support optional input, output and recipe IDs.

Use the staged Forge core binary. Then run the following from this directory.

```sh
../gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1
```

Dedicated server and combined pack acceptance remain necessary before release.

The combined development server verified an empty basic energy cube at exactly zero joules. Run the core GameTests with `-Pacceptance -PstoragePack -PallIntegrations` after publishing the matching adapters locally. Recipe attribution on this Forge build still needs in-game testing.

For stored chemicals and energy, all linked Quantum Entangloporters on a single active inventory frequency contribute one reading. Unlinked and invalid frequencies are unavailable. A private frequency with the same name and another owner is separate.

Measure connected cables, pipes, tubes and transporters or set sustained flow targets for a dedicated line. See the [transport guide](../docs/TASKS.md#transport-objectives) for units and attribution limits.
