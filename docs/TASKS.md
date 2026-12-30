# Task reference

These IDs target 1.21.1. Check the [task matrix](COMPATIBILITY.md) for other releases.

Task IDs start with `questweft_mekanism:`. Set a nonnegative threshold and choose minimum, maximum or exact comparison in FTB Quests. Duration is measured in consecutive server ticks. Zero requests a single qualifying reading. At 20 TPS, 12,000 ticks is ten minutes.

An unavailable reading never satisfies a comparison, even a maximum of zero. Missing targets, missing tank or power interfaces, invalid filters and unformed structures are unavailable. Leave the filter blank unless a row specifies a filter. Use block registry IDs, for example `mekanism:basic_smelting_factory`, for block filters.

| ID | Reading | Filter |
|---|---|---|
| cable_nodes, pipe_nodes, tube_nodes, transporter_nodes | Connected Universal Cables, Mechanical Pipes, Pressurized Tubes or Logistical Transporters on the bound network | |
| cable_capacity, cable_energy | Capacity and current cable network buffer in whole J | |
| pipe_capacity, pipe_fluid | Capacity and current Mechanical Pipe buffer in mB | |
| tube_capacity, tube_chemical | Capacity and current Pressurized Tube buffer in mB | |
| pipe_transfer, tube_transfer | Amount accepted from this network in its last distribution pass in mB/t | |
| machine_active | Server active flag, 1 or 0 | Optional block |
| factory_lanes | Number of lanes actively processing in this factory tick | Optional block |
| factory_usage | Energy spent processing across factory lanes in J/t | Optional block |
| upgrades | Installed upgrade count | Optional speed, energy, filter, chemical, muffling, anchor or stone_generator |
| miner_output | Items inserted directly into the Digital Miner when mining | Output item ID |
| miner_active | Digital Miner active flag, including the delay between attempts | |
| chemical_stock | Sum of matching internal chemical tank contents in mB | Required chemical ID, e.g. `mekanism:hydrogen` |
| energy_stored | Internal energy in joules, including matrix storage | Optional block |
| qio_stock | Item count on the currently linked valid QIO frequency | Optional item ID with default components |
| qio_capacity | Maximum item count on that frequency | |
| qio_types | Number of distinct item types currently stored on the frequency | |
| qio_type_capacity | Maximum item types supported by the frequency | |
| qio_drives | Number of drives installed on the frequency | |
| matrix_cells | Installed induction cells | |
| matrix_providers | Installed induction providers | |
| matrix_transfer | Rated maximum transfer in J/t | |
| matrix_energy | Current matrix charge in J | |
| matrix_formed | 1 for a formed Induction Matrix | |
| matrix_capacity | Cell storage capacity in J | |
| matrix_capacity_fe | Cell capacity converted to whole FE by Mekanism when enabled | |
| matrix_input | Input in J during the last matrix tick | |
| matrix_output | Output in J during the last matrix tick | |
| boiler_formed, turbine_formed, fusion_formed, fission_formed, sps_formed | 1 per distinct formed structure, including idle structures | |
| boiler_heaters | Installed superheating elements | |
| boiler_water, boiler_steam | Current tank contents in mB | |
| turbine_blades, turbine_condensers, turbine_coils, turbine_vents | Installed components of the selected kind | |
| turbine_input | Last steam intake in mB/t, including steam retained in the tank | |
| boiler_rate | Thermoelectric Boiler water boiled in mB/t | |
| evaporation_height | Formed plant height in blocks | |
| evaporation_output | Current contents of the output tank in mB | |
| evaporation_formed | 1 for a formed Thermal Evaporation Plant | |
| chemical_production | Total Chemical Oxidizer output in mB | Input item and output chemical ID |
| chemical_consumption | Total Chemical Crystallizer input consumed in mB | Chemical ID in Output |
| sps_master | 1 at the casing or port that ticks the formed SPS, 0 at its other casings and ports | |
| sps_antimatter_produced | Total antimatter inserted by SPS reactions in mB | |
| sps_polonium_consumed | Total polonium consumed by SPS reactions in mB | |
| sps_energy | Energy received by the Supercritical Phase Shifter in J/t | |
| sps_antimatter | Antimatter held in the SPS output tank in mB | |
| sps_production | Antimatter inserted by SPS processing in the last 20 ticks, mB | |
| sps_consumption | Polonium removed by SPS processing in the last 20 ticks, mB | |
| fusion_plasma, fusion_case | Current plasma and casing temperatures in whole K, requires Generators | |
| fusion_fuel | D-T fuel tank stock in mB, requires Generators | |
| fission_fuel, fission_waste | Fissile fuel and nuclear waste tank stock in mB, requires Generators | |
| fission_damage | Rounded reactor damage percentage from Mekanism, requires Generators | |
| fission_burn_rate | Actual fuel consumption on the most recent reactor tick in whole µB/t, requires Generators | |
| fusion_burning | Fusion burning flag, 1 or 0, requires Generators | |
| fission_burning | Fission burn rate positive, 1 or 0, requires Generators | |
| fission_boil | Fission coolant boiled in mB/t, requires Generators | |
| turbine_flow | Industrial Turbine steam processed in whole mB/t, requires Generators | |

## Checking fields after migration

Back up the quest book before loading an older chapter. Start with a single loaded link, the right machine and a known recipe. Check each field against the [version matrix](COMPATIBILITY.md). Keep a control task open before processing. A dependent task unlocked by that operation may need another batch.

| Task family | Fields and units | When a goal stalls |
| --- | --- | --- |
| Factory or machine operation | Count completed operations. Input and Output are item IDs. Leave Recipe blank on 1.12.2. | Power the machine, clear the output and check the machine family. A blocked lane or an unrelated inventory insertion earns nothing. |
| Machine and factory yield on 1.20.1 | Use `machine_output` or `factory_output` with Count in primary items and the matching recipe and item filters. | Check the primary item and actual yield. A random secondary roll cannot satisfy the primary goal. |
| Chemical stock | Supply a gas name on 1.12.2 or the chemical ID for the port. Threshold is in mB. | An invalid or ambiguous selector is unavailable even at exact zero. On 1.20.1 add the registry prefix for overlapping names. |
| Oxidizer and 1.20.1 Pigment Extractor | Count mB. Optional Input is the consumed item. Output is the chemical. Leave Recipe blank. | Check the exact item and tank space. A generic item callback cannot stand in for oxidation on 1.21.1. |
| Crystallizer, SPS and 1.20.1 Chemical Washer | Count mB. Output identifies the chemical measured, including the consumed chemical on a usage goal. Leave Input and Recipe blank. | Check the measured side of the reaction. For cumulative SPS goals link the ticking master. A tank refill alone cannot complete a conversion goal. |
| QIO and transporter item orders on 1.20.1 and 1.21.1 | Count items. Filter Output by item ID. Leave Recipe blank. On 1.20.1 an optional Input filter matches the same moved item. On 1.21.1 leave Input blank. | Bind each endpoint. A blocked destination earns no arrival credit. The exporter may already have dispatched to the line. |
| Miner output on 1.20.1 and 1.21.1 | Filter by the stored drop in Output. Count items. Leave Input and Recipe blank. | Check space in the miner’s own slots. A scan or later overflow recovery earns nothing. |

On [Forge 1.16.5](evidence/1.16.5/README.md#eligibility-filters-and-reformation), the optional block selector for factory lanes and usage requires a factory. Miner activity takes a Digital Miner. Matrix objectives take an induction casing or port. Unsupported chemical fields can block progress until cleared. For [Forge 1.20.1](evidence/1.20.1/mekanism.md#supported-filters-on-stored-and-synced-tasks) the matching Core clears unsupported selectors on load and packet receipt for the 11 listed tasks. Reopen the quest and verify Output and Count before saving a migrated book.

## Transport objectives

Link an actual transmitter. Set **Pipe network output** to minimum 250 with a duration of 200 ticks to require ten seconds of steady 250 mB/t output at 20 TPS. A loaded tank without a receiving machine cannot satisfy this. Leave the filter blank. These readings span the whole connected grid, including sections outside a radius or claim containing the linked endpoint. Use dedicated lines for a team's objective. A reconfigured grid can include other teams' consumers.

Capacity and buffer amounts measure the network itself. They exclude adjacent machines. Transfer tasks count all fluids or chemicals accepted downstream, including recirculated material. They do not prove production, a particular resource, consumption or permanent delivery. Use a verified machine order for those goals. Use `transporter_nodes` for connected transmitters and the version-specific arrival tasks below for accepted items. On Mekanism 9, Pressurized Tubes carry gas. Consult [transport examples](../examples/transport.snbt) for two modern FTB task fragments.

Each distinct live grid contributes once, even when several transmitters are linked. A detached transmitter is unavailable. When a network splits, each side needs a loaded bound endpoint to be included. A merge restores a shared reading once Mekanism commits its topology.

## Mining and energy consumption

Link the Digital Miner and set `miner_output` to two `minecraft:gold_block` items. A scan, full inventory, refill or overflow retry gives no credit. One block can yield several drops. Use `miner_active` for machine activity during the delay between attempts.

In the [smelter example](../neoforge-1.21.1/examples/miner-and-smelter.snbt), open the energy and processing tasks in parallel. Core’s `questweft:energy_consumption` sums actual machine recipe debits in FE. Mekanism converts each positive debit from joules and rounds it separately. Disabled FE conversion gives no FE credit. External drains, the miner motor and generator output are excluded. Other linked machines can contribute. The last debit and its operation share credit restrictions on the same lane. A second lane can satisfy a newly unlocked task even in that tick. See [verification and limits](../neoforge-1.21.1/docs/miner-and-smelter.md).

## Chemical orders

Use **Count** for mB. A window of zero accumulates committed quantities. For rolling production choose a window in server ticks. Leave **Recipe** blank for chemical and SPS tasks. They verify actual tank and item changes around the processing method and do not supply a recipe ID.

- For a Chemical Oxidizer, bind the machine, select **Oxidizer chemical produced**, set Input to `minecraft:coal`, Output to `mekanism:carbon` and Count to 100 on 1.21.1. Stock changes caused by draining a tank do not count.
- For a Chemical Crystallizer, put the chemical **consumed** in the Output field and leave Input blank. For example, `mekanism:clean_iron` with Count 200 requires consumption of 200 mB of clean iron slurry. To count the crystals themselves, use the core **Item production** task with Output `mekanism:crystal_iron`. The crystallizer supplies no input item or recipe ID.
- Leave both item fields empty for SPS tasks. Bind the master casing or port. Use **SPS reaction source** with a minimum of 1 on a single endpoint to identify it. Alternatively link all owned SPS casings and ports, then select LINKED. Only the master emits the cumulative events. Recheck the binding after rebuilding the SPS. For a bucket of freshly made antimatter set **SPS antimatter produced (total mB)** to Count 1000. Converting a pellet in an oxidizer cannot advance this task.
- Forge 1.12.2 uses gas names. On 1.16.5 and 1.20.1 only, if multiple chemical registries contain the same ID, prefix the crystallizer filter with `gas/`, `slurry/`, `pigment/` or `infusion/` as applicable. Use the bare ID for unambiguous names. The oxidizer processes gases only on these two releases.

The [example orders](../examples/chemical-orders.snbt) target 1.21.1. They each belong in a separate quest. These tasks count actual conversions. A pack with reversible recipes can permit repeated processing of the same materials. Restrict inputs or use the dedicated SPS tasks if that matters.

## Chemical throughput and reactor safety

Link the SPS casing or port. To require at least 1 mB of newly manufactured antimatter per server second for one minute, select **SPS antimatter produced**, minimum 1, duration 1200. The output is credited inside the reaction before automatic ejection. Input consumption counts the actual polonium removed even when the batch has yet to yield antimatter. Neither moving stored chemicals nor supplying power without processing earns credit. Both readings cover the previous 20 completed ticks, exclude the current tick and restart their warm-up after a gap. These are rates. Use `sps_antimatter` to require 1,000 mB physically present in the output tank.

For a reactor challenge, require **Fissile fuel burned** at minimum 500 µB/t (0.5 mB/t) while limiting **Reactor nuclear waste stock** with a separate maximum task. Use a single reactor link when all conditions must describe one structure. The burn probe reads actual consumption, independent of the configured limit. Damage follows Mekanism's rounded display and can read zero with small amounts of damage.

## Three-stage iron processing

Use [the 1.21.1 example](../examples/iron-chain.snbt) with a linked Crusher, Enrichment Chamber and Energized Smelter. Require all three tasks in the same quest. Each input and output pair must be verified at its own machine. The tasks establish that the team performed each step. They cannot trace an individual stack after it leaves a machine or require the steps to occur in order.

## Equipment and performance

To require two installed providers and actual charging, create two tasks on the same linked matrix. Set **Induction Matrix providers** to a minimum of 2. Set **Induction Matrix charging (J/t)** to a positive minimum and a suitable duration. The transfer limit indicates what the structure can handle. The charging task reads actual gross input, including any recirculation.

## Shared readings

Use SINGLE for the team's primary link or LINKED for all its links. An operator can assign additional targets with `/questweft add Alex 13 64 30`. CLAIMED requires FTB Chunks. RADIUS centers on the primary link. Set a dimension ID for DIMENSION or AREA. AREA also needs two inclusive corners, such as `0 60 0 32 80 32`. SUM combines qualifying readings. LOWEST and HIGHEST select the extremes.

When a task includes several targets, two QIO drive arrays on the same frequency represent one stock and capacity reading. Changing one array to a different frequency gives it a separate reading. Frequencies with the same private name belonging to different owners remain separate. An unlinked array has no QIO reading.

The same rule applies to energy and chemical stock on Quantum Entangloporters. Frequency identity comes from the current server frequency object. Two links to the same frequency count once. An unlinked port is unavailable. On 1.12.2 use `chemical_stock` with the legacy gas name or `energy_stored` for shared frequencies. The original `gas_stored` and `energy_joules` tasks remain local.

A formed multiblock contributes once through any number of its ports, casings or linked internal components. For example, measuring a matrix through both induction ports and a cell reports the whole matrix energy once. An energy block filter still applies to the bound block. Disassembly makes the structure unavailable, including any internal cell that loses its link. Standalone tanks and machines remain separate. Machine activity, upgrades, factory lanes and energy consumption stay local to each machine.

## Machine and factory completion counts

| Operation | Standalone | Factory |
|---|---|---|
| Smelting, crushing, enriching, compressing, injecting, purifying | All versions | All versions |
| Metallurgic infusing, combining, sawing | All versions | All versions |
| Painting, nucleosynthesis | Mekanism 10 | — |

Use `questweft_mekanism:machine_processing` for standalone machines. For example, link an Energized Smelter, choose **Completed Mekanism machine operations**, set input to `minecraft:raw_iron`, output to `minecraft:iron_ingot` and count to 64. Use `minecraft:iron_ore` as input on Minecraft 1.12.2 and 1.16.5. On 1.12.2 leave recipe blank because the upstream recipes have no registered IDs. Each task covers its own machine family, so upgrading to a factory changes which task receives credit.

Use `questweft_mekanism:factory_processing` to count operations in the table above at the bound factory. Set `count` to the desired number of operations. The optional `input` and `output` fields take item registry IDs. The `recipe` field takes the exact Mekanism recipe holder ID. Vanilla smelting recipes adapted by Mekanism use a synthetic path, such as `minecraft:/mekanism_generated/iron_ingot_from_smelting_raw_iron`. Leave the recipe field blank to accept any recipe satisfying the item filters.

Each accepted batch counts once per actual operation. A single recipe yielding three items counts once. Different lanes can finish in the same tick. Input consumption and successful output insertion must both occur in the same recipe handler. Inventory changes outside the handler do not count. For chemical-assisted recipes, match the item input and output. Use the recipe ID on Mekanism 10 to distinguish chemicals. These events give no credit for chemical consumption. Combining requires both inputs to be consumed. Match the main item in the input field. The saw operation filter uses the primary output. A byproduct alone cannot establish that operation. See [legacy secondary results](#legacy-secondary-results) for a separate item goal.

The core `questweft:item_production` task also receives the actual item yield of these verified operations. A batch producing three items credits three units to this task and one operation to the machine task. Only count final products if intermediate stages should not contribute.

## Rate and batch settings

The core editor can combine a processing count with a rolling window. For a throughput challenge set count to 20, batches to 1 and window to 1200 ticks. This requires 20 verified operations within the latest minute at 20 TPS. For a cumulative challenge set count to 20, batches to 5 and window to zero. This requires 100 operations. A single operation can yield several items, so these examples count operations independently of yield.

## Authoring limits

- Factory activity and miner activity show operation. Neither counts completed recipes or mined blocks.
- QIO stock and tank stock objectives measure current contents at the assigned target. A player can satisfy stock requirements by supplying existing resources. Matrix I/O can include recirculation. These measurements cannot establish provenance.
- Binding authorizes a location and block type. A replacement of the same type or a change to a QIO frequency may change whose resources are visible. Use operator-controlled assignments and revoke them before ownership changes. Bind a QIO component only when its full frequency is in scope.
- For a machine activity task, specify the exact block when identity matters. Different machine types use their active flag for different purposes.

## Chemical selector recovery on Forge 1.12.2

For a saved oxidizer or crystallizer goal, clear recipe filters that the provider cannot observe. Clear the crystallizer item input too. The [installed run without Generators](evidence/1.12.2/README.md#chemical-filters-and-absent-generators) rejected those three stale configurations. A clay ball input on the oxidizer earned 125 oxygen units.

## Transporter arrivals on Forge 1.12.2

Link a logistical transporter, select `transporter_insertions` and leave the filter blank. The last 20 completed ticks include inventory acceptances across the network. A blocked offer and an item still in flight contribute zero. Recirculation can count an item again. Restart clears the window. See the [physical chest trial](evidence/1.12.2/transporter.txt).

## QIO and transporter orders on NeoForge 1.21.1

Select `qio_import` on the importer, `qio_export` on the exporter and `transporter_delivery` on the final logistical transporter. Link each block to the intended team. Filter by output item or leave it empty. Set count in items, with window zero for cumulative totals. A shared frequency alone grants no credit. Dispatch can precede arrival, and rerouting may change which team owns the final link. Internal hops and returns home give no delivery credit. Circulation can satisfy these totals.

In the [route trial](../neoforge-1.21.1/docs/qio-route.md), nine bread entered QIO. Three went directly to a barrel. The other six reached a second barrel through the transporter. The three counters finished at 9, 9 and 6.

## Legacy secondary results

On Forge 1.12.2 keep the primary output filter on the saw operation. Use `questweft:item_production` for a byproduct. A successful roll credits newly inserted units only. The [power and oxygen chapter](../forge-1.12.2/README.md#import-the-power-and-oxygen-chapter) also shows legacy gas naming. For the historical trial instructions use `-PquestweftMaven` for the staged file repository in current builds.
