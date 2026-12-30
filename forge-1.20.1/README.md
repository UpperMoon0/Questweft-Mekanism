# Questweft Mekanism for Forge 1.20.1

This development target uses Java 17, Forge 47.4.21, Mekanism 10.4.16.80, MixinExtras Forge 0.4.1 and Questweft 0.0.1. Install the [matching core and FTB dependencies](https://github.com/UpperMoon0/Questweft/tree/feat/initial-implementation/forge-1.20.1) on both sides.

Questweft Mekanism bundles MixinExtras Forge 0.4.1 via Forge Jar-in-Jar. Both client and server require MixinExtras Forge 0.4.1 or later. No separate installation is needed.

The optional Generators module uses the same version. Gas, infusion, pigment and slurry registries are separate in this release. For chemical stock, qualify ambiguous IDs with `gas/`, `infusion/`, `pigment/` or `slurry/`. Joule readings truncate the fractional part of FloatingLong. To compare a Forge Energy target, use `energy_input_fe`, `matrix_energy_fe`, `matrix_capacity_fe` or `turbine_power_fe`. These read the current Mekanism conversion rate before rounding. They become unavailable if Forge Energy integration is disabled.

Use the [scope guide](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/scopes.md) to select team links, dimension, area, radius or claims. Read the [task reference](../docs/TASKS.md) for units and supported operations.

Use `machine_processing` for [standalone operations](../docs/TASKS.md#machine-and-factory-completion-counts). Use `factory_processing` for their factory counterparts. Both support optional input, output and recipe IDs.

Try the [iron washing chapter](../docs/evidence/1.20.1/examples/chapters/weft_iron.snbt) with the [import instructions and task settings](../docs/evidence/1.20.1/mekanism.md). Link a Chemical Washer and supply 32 mB dirty iron and 160 mB water. The newly unlocked clean slurry order starts at zero. Supply another 1 mB dirty iron and 5 mB water to advance it.

The base mod supplies 65 objectives. Installing matching Generators on both sides adds 34 more. `energy_input` reads the last energy received in whole J/t. `miner_output` counts drops immediately stored in the miner’s main slots and excludes overflow recovery. A transporter counts only final accepted deliveries. Repeated transfers can earn repeated credit.

Use `sps_master` to identify the elected source for SPS reactions. Link it and select `mekanism:antimatter` for `sps_antimatter_produced`. The pellet is a separate item. For `chemical_consumption`, a purification chamber spends oxygen on intermediate ticks and a metallurgic infuser consumes infusion at completion. The chemical count can advance before the final item. To measure finished clumps or alloy, use `machine_output`.

Track actual power with the core [FE counters](../docs/evidence/1.20.1/energy.md). Link the machine for recipe consumption or the generator for production. Charge received from a cable and power spent on a recipe are separate events.

See the [runtime evidence](../docs/evidence/1.20.1/mekanism.md), [network restart](../docs/evidence/1.20.1/transit.md) and [Generators restoration](../docs/evidence/1.20.1/generator-restore.md).

To test against a staged Forge core binary, run the following from this directory.

```sh
../gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1
```

Dedicated server and combined pack acceptance remain necessary before release.

The combined development server verified an empty basic energy cube at exactly zero joules. Run the core GameTests with `-Pacceptance -PstoragePack -PallIntegrations` after publishing the matching adapters locally. The [Forge workshop runs](../docs/evidence/1.20.1/mekanism.md#operation-boundaries) verified smelting, QIO transfers, final delivery, pigment extraction and washing. Live excavation, a continuous waste-to-antimatter chain, sustained hot reactors, transport across unloaded chunks and QIO restart recovery remain unverified.

For stored chemicals and energy, all linked Quantum Entangloporters on a single active inventory frequency contribute one reading. Unlinked and invalid frequencies are unavailable. A private frequency with the same name and another owner is separate.

Measure connected cables, pipes, tubes and transporters or set sustained flow targets for a dedicated line. See the [transport guide](../docs/TASKS.md#transport-objectives) for units and attribution limits.
