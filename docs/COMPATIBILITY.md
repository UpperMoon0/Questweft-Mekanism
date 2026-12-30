# Task compatibility

The table covers the Questweft Mekanism 0.0.1 development builds. Use the same versions on client and server. Each ID follows the namespace `questweft_mekanism:`. **G** requires the matching optional Mekanism Generators release on both sides. A dash means the task is unavailable. A listed task is implemented. For test coverage see [validation](DEVELOPMENT.md).

| Minecraft | Loader | Mekanism and optional Generators | Tasks with Generators |
|---|---|---|---:|
| [1.12.2](../forge-1.12.2/README.md) | Forge | 9.8.3.390 | 60 |
| [1.16.5](../forge-1.16.5/README.md) | Forge | 10.1.2.457 | 81 |
| [1.20.1](../forge-1.20.1/README.md) | Forge | 10.4.16.80 | 94 |
| [1.21.1](../README.md) | NeoForge | 10.7.20.86 | 81 |

There is no qualifying stable Mekanism artifact for NeoForge 26.1.2 in the [reviewed catalogs](UPSTREAM.md). Development branches use a different recipe transaction lifecycle.

| Task IDs | 1.12.2 | 1.16.5 | 1.20.1 | 1.21.1 |
|---|---|---|---|---|
| `fusion_deuterium`, `fusion_tritium`, `fusion_water`, `fusion_steam` | — | G | G | — |
| `fusion_injection` | — | — | G | — |
| `fission_water`, `fission_heated` | — | G | G | — |
| `fission_coolant` | — | G | — | — |
| `fission_gas_coolant`, `fission_temperature` | — | — | G | — |
| `turbine_production` | — | G | — | — |
| `turbine_steam` | — | G | G | — |
| `turbine_power`, `turbine_condensate` | — | — | G | — |
| `machine_output`, `factory_output`, `energy_input` | — | — | Yes | — |
| `slurry_used`, `slurry_cleaned` | — | — | Yes | — |
| `pigment_extracted` | — | — | Yes | Yes |
| `pigment_used`, `slurry_consumed`, `slurry_washed`, `infusion_consumed` | — | — | — | Yes |
| `infusion_consumption` | Yes | — | — | — |
| `miner_output` | Yes | — | Yes | Yes |
| `qio_import`, `qio_export`, `transporter_delivery` | — | — | Yes | Yes |
| `chemical_production`, `chemical_consumption` | Gas | Yes | Yes | Yes |
| `sps_master`, `sps_antimatter_produced`, `sps_polonium_consumed` | — | Yes | Yes | Yes |
| `machine_processing`, `factory_processing` | Yes | Yes | Yes | Yes |
| `machine_active`, `miner_active`, `upgrades`, `factory_usage` | Yes | Yes | Yes | Yes |
| `factory_lanes` | Installed | Active | Active | Active |
| `factory_active_lanes`, `factory_partial` | Yes | — | — | — |
| `energy_joules`, `gas_stored` | Yes | — | — | — |
| `energy_stored`, `chemical_stock` | J and gas | Yes | Yes | Yes |
| `cable_nodes`, `cable_capacity`, `cable_energy` | Yes | Yes | Yes | Yes |
| `pipe_nodes`, `pipe_capacity`, `pipe_fluid`, `pipe_transfer` | Yes | Yes | Yes | Yes |
| `tube_nodes`, `tube_capacity`, `tube_chemical`, `tube_transfer` | Gas | Yes | Yes | Yes |
| `transporter_insertions` | Yes | — | — | — |
| `transporter_nodes` | Yes | Yes | Yes | Yes |
| `matrix_formed`, `matrix_cells`, `matrix_providers` | Yes | Yes | Yes | Yes |
| `matrix_capacity`, `matrix_capacity_fe`, `matrix_energy` | Yes | Yes | Yes | Yes |
| `matrix_transfer`, `matrix_input`, `matrix_output` | Yes | Yes | Yes | Yes |
| `matrix_storage` | Alias | — | — | — |
| `boiler_rate`, `evaporation_formed`, `evaporation_height`, `evaporation_output` | Yes | Yes | Yes | Yes |
| `qio_stock`, `qio_capacity`, `qio_types`, `qio_type_capacity`, `qio_drives` | — | Yes | Yes | Yes |
| `sps_energy`, `sps_antimatter` | — | Yes | Yes | Yes |
| `sps_production`, `sps_consumption` | — | Yes | Yes | Yes |
| `fusion_plasma`, `fusion_case`, `fusion_fuel` | G | G | G | G |
| `fission_fuel`, `fission_waste`, `fission_damage`, `fission_burn_rate` | — | G | G | G |
| `boiler_formed`, `boiler_heaters`, `boiler_water`, `boiler_steam` | Yes | Yes | Yes | Yes |
| `turbine_formed`, `turbine_blades`, `turbine_condensers`, `turbine_coils`, `turbine_vents`, `turbine_input` | G | G | G | G |
| `fusion_formed` | G | G | G | G |
| `fission_formed` | — | G | G | G |
| `sps_formed` | — | Yes | Yes | Yes |
| `fusion_burning`, `turbine_flow` | G | G | G | G |
| `fission_burning`, `fission_boil` | — | G | G | G |

## Forge 1.16.5 generator readings

Install matching Generators 10.1.2.457 on both sides. Link a casing on the formed structure and leave the filter blank. The four fusion readings measure stored deuterium, tritium, water and steam in mB. For fission, `fission_water` reads fluid coolant, `fission_coolant` reads gas coolant and `fission_heated` reads heated coolant, all in mB. Use `turbine_steam` for stored steam in mB and `turbine_production` for the displayed rate in whole J/t. The rate cannot establish cumulative energy delivery.

The [freight chapter](evidence/1.16.5/README.md) uses Core’s `questweft:item_throughput` for QIO and final transporter deliveries. Both directions count, so 12 bread in and 12 out give 24. Use `questweft:item_production` for retained Digital Miner drops on this port. Leave input and recipe blank. The separate Forge 1.20.1 and NeoForge task IDs do not apply here.

## Forge 1.20.1 workshop

Try the [iron washing chapter](evidence/1.20.1/mekanism.md#import-the-workshop). A wash that completes `slurry_used` cannot also advance a newly unlocked `slurry_cleaned` order. For machines and factories, switch from `machine_processing` or `factory_processing` to the corresponding output task to count primary items instead of batches. Recalculate the target for recipes yielding multiple items.

When moving Generators objectives from 1.16.5, replace `fission_coolant` with `fission_gas_coolant` and `turbine_production` with `turbine_power`. Keep the original mB and J/t thresholds respectively. `fusion_injection` measures the configured rate in mB/t, `fission_temperature` measures whole kelvin and `turbine_condensate` measures stored water in mB.

## Moving a quest between versions

- For oxidizer and crystallizer totals, use the gas name on 1.12.2 or the chemical ID on later releases. See the [filter rules](TASKS.md#chemical-orders). The universal `questweft:item_production` task accepts verified output from standalone and factory item processing and crystallizers on all four targets.
- For parallel work use `factory_active_lanes` on 1.12.2 and `factory_lanes` on later versions. The original 1.12.2 lane ID retains its installed-slot meaning for saved quests.
- On 1.12.2 use input and output item IDs and leave the recipe field blank. Mekanism 9.8 has no registry IDs for these recipes. See the [operation table](TASKS.md#machine-and-factory-completion-counts) for machine families by generation.
- For gas storage use a gas name on 1.12.2. Use a chemical registry ID on the other releases. On 1.16.5 overlapping stock names across distinct chemical registries are unavailable. On 1.20.1 qualify overlapping stock names with `gas/`, `infusion/`, `pigment/` or `slurry/`. On 1.21.1 the chemical registry is unified.
- Matrix capacity in FE uses the server's own conversion. A disabled conversion makes the task unavailable. The old `matrix_storage` ID means capacity in joules. Use `matrix_energy` for stored charge.
- Mekanism 9.8 predates QIO, SPS and fission. The existing fusion and turbine probes require Generators. Use a reactor block for fusion and a casing or valve for turbine flow. Multiple endpoints on one formed structure contribute once.
