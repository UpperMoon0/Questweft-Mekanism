# Questweft Mekanism for Forge 1.16.5

Install Mekanism 10.1.2.457 and Questweft 0.0.1 with Forge 36.2.42 and the matching core FTB dependencies. This adapter is experimental. With a staged core, run `../gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1` here.

## Native tasks

Use the Quest Linker to assign a machine to your team. Choose a task in FTB Quests and set the threshold, comparison and duration in ticks. For example, choose **Active factory lanes**, minimum 2 and duration 1200 to require two concurrently active lanes for one minute at 20 TPS. For **Stored chemical** enter `mekanism:oxygen` and minimum 1000 to check one bucket of oxygen.

All names below use the `questweft_mekanism` namespace. Supply an optional exact machine block ID for machine activity, factory lanes, factory usage, miner, energy and matrix tasks. Other tasks use the listed filter or a blank field.

| Task | Reading |
| --- | --- |
| machine_processing, factory_processing | [Verified operations](../docs/TASKS.md#machine-and-factory-completion-counts) in standalone machines and factories respectively. Optional recipe, input and output registry IDs |
| qio_stock, qio_capacity | Stored item count or capacity across a live QIO frequency, shared across endpoints. Stock accepts an optional default-stack item ID |
| matrix_energy, matrix_transfer | Stored charge in J and transfer rating in J/t |
| evaporation_height, evaporation_output | Formed plant height in blocks and output stock in mB |
| qio_types, qio_type_capacity, qio_drives | Distinct stored types, maximum type count and installed drives per frequency |
| matrix_capacity_fe | Cell capacity in whole FE using the configured conversion when enabled |
| boiler_rate, evaporation_formed | Boiler output in mB/t and thermal plant formation flag |
| chemical_production, chemical_consumption | Chemical Oxidizer output and Chemical Crystallizer consumption totals in mB. See [filter rules](../docs/TASKS.md#chemical-orders) |
| sps_master, sps_antimatter_produced, sps_polonium_consumed | Identify the master for binding, count SPS antimatter and polonium in mB |
| sps_energy, sps_antimatter | Received energy in whole J/t and stored antimatter in mB |
| sps_production, sps_consumption | Actual antimatter inserted and polonium removed by the SPS over 20 consecutive server ticks, in mB |
| fusion_deuterium, fusion_tritium, fusion_water, fusion_steam | Separate gas and water tank levels in mB with Generators |
| fission_water, fission_coolant, fission_heated | Water, gas coolant and heated coolant tank levels in mB with Generators |
| turbine_steam, turbine_production | Steam in mB and displayed generation rate in whole J/t with Generators |
| fusion_plasma, fusion_case, fusion_fuel | Plasma and casing temperature in K and D-T stock in mB with Generators |
| fission_fuel, fission_waste | Stored fissile fuel and nuclear waste in mB with Generators |
| fission_damage, fission_burn_rate | Displayed damage percent and consumed fuel in µB/t with Generators |
| fusion_burning, fission_burning | Reactor burn flags with Mekanism Generators 10.1.2.457 |
| fission_boil, turbine_flow | Fission boil rate and turbine flow in mB/t with Generators |
| machine_active, miner_active | Activatable machine or Digital Miner state, 0 or 1 |
| upgrades | Installed upgrades. Filter by upgrade name such as `speed` or leave blank for all |
| factory_lanes | Number of lanes reporting active processing in the last factory update |
| factory_usage | Factory energy consumption in whole joules per tick |
| chemical_stock | Stored mB for one required chemical ID in the gas, slurry, pigment or infusion registry |
| energy_stored | Stored energy in whole joules, including formed matrices |
| matrix_formed | 1 for a formed Induction Matrix |
| matrix_capacity | Maximum storage in whole joules |
| matrix_input, matrix_output | Last gross input and output in whole joules per tick |
| matrix_cells, matrix_providers | Installed cells and providers |

Bind a casing or port. Multiple links to one formed structure share its live identity and count once per objective. Standalone induction cells are excluded from energy stock to avoid double counting. Mekanism's FloatingLong conversion drops fractions and saturates at the signed long maximum. Unknown or ambiguous chemical IDs, missing tanks, unformed structures and overflowing chemical totals are unavailable. Stock can come from transfers and gross flow can include recirculation. Neither proves recipe completion.

The factory adapter reads the private boolean array `TileEntityFactory.activeStates` because its public progress counters also include stalled work. A binary test checks this field against the pinned jar. The required accessor and processing hooks must match the pinned version. Completion tasks validate changes at the recipe input and output handlers. Use an Energized Smelter with input `minecraft:iron_ore`, output `minecraft:iron_ingot` and count 64 to try standalone processing. The other probes use Mekanism's chemical registries, native tank and energy accessors, and MatrixMultiblockData. See the [dedicated server runs, source references and remaining coverage](../docs/evidence/1.16.5/README.md).

For stored chemicals and energy, all linked Quantum Entangloporters on a single active inventory frequency contribute one reading. Unlinked and invalid frequencies are unavailable. A private frequency with the same name and another owner is separate.

Measure connected cables, pipes, tubes and transporters or set sustained flow targets for a dedicated line. See the [transport guide](../docs/TASKS.md#transport-objectives) for units and attribution limits.

### Movement and mined items

Use the core `questweft:item_throughput` task and link a QIO importer, QIO exporter or the final logistical transporter beside the receiver. Filter by item ID if needed. Count each accepted import, export or last-hop transfer. Linking both QIO directions counts items on the way in and on the way out. Returned transporter stacks give no credit. A loop can inflate throughput, so use a dedicated route. Use `questweft:item_production` for drops stored by a linked Digital Miner. Leave recipe and input blank for these events.

Try the [Mekanism freight chapter](../docs/evidence/1.16.5/chapters/0000000000763200.snbt) for three playable orders.

### Troubleshooting structure measurements

Bind a matrix casing or port to measure charge. Internal cells are excluded to prevent counting the same joules twice. When changes deep inside a boiler do not update the task, check the structure with a Mekanism Configurator. Mekanism 10.1 can keep reporting a formed structure after a change that did not notify the shell. The [source notes](../docs/UPSTREAM.md#forge-1165-details) describe this case.

### Checking an older machine chapter

The block selector accepts a factory for lanes and energy usage, a Digital Miner for miner activity, and an induction casing or port for matrix objectives. Leave the optional filter empty for all matching blocks. A chemical stock filter must use a unique registered ID such as `mekanism:lithium`. Unknown, empty and ambiguous chemical IDs are unavailable, including for an exact-zero target.

Clear any old recipe ID from the oxidation, crystallization and SPS quantity tasks. Clear old input fields on the crystallizer and SPS tasks too. An oxidizer can still check a real input item, such as `mekanism:dust_lithium`. Leave the measured chemical in the output field. See the [real machine line and reformation checks](../docs/evidence/1.16.5/README.md#chemical-line-factory-lanes-and-four-additional-structures).
