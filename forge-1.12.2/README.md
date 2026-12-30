# Questweft Mekanism for Forge 1.12.2

This experimental adapter uses Java 8, Forge 14.23.5.2864, Mekanism 1.12.2-9.8.3.390, Questweft 0.0.1, FTB Quests 1202.9.0.15, FTBLib 5.4.7.2 and Item Filters 1.0.4.2. Install these on client and server. Install optional Mekanism Generators 9.8.3.390 for the turbine and fusion reactor tasks. Legacy tasks and units differ from modern targets.

## Authoring

Use the Questweft Linker on a machine you placed, or have an operator run `/questweft bind Alex x y z`. In FTB Quests select **Operating Digital Miner**, set MINIMUM 1 and duration 1200 to require 60 seconds of continuous operation at 20 TPS. Merely pressing Start is insufficient. Set a separate **Induction Matrix capacity (J)** task to MINIMUM 1,000,000,000 with duration zero to check one billion joules. Link a casing or port and choose LINKED when the team monitors multiple devices.

All IDs use the `questweft_mekanism` namespace. Filters are optional namespaced block IDs except where specified. Legacy block IDs often cover several metadata variants.

| Task | Server reading |
| --- | --- |
| chemical_production | Total Chemical Oxidizer output in mB. Set Output to a gas name, optionally restrict Input to an item ID |
| chemical_consumption | Total Chemical Crystallizer gas consumed in mB. Set Output to the gas name, leave Input blank |
| boiler_formed, turbine_formed, fusion_formed | 1 per formed structure |
| boiler_water, boiler_steam | Stored mB |
| boiler_heaters | Installed superheating elements |
| turbine_blades, turbine_condensers, turbine_coils, turbine_vents | Component count |
| turbine_input | Last steam intake in mB/t |
| machine_processing | Completed standalone smelting, crushing, enriching, compressing, injecting, purifying, infusing, combining or sawing operations |
| factory_processing | Completed smelting, crushing, enriching, compressing, injecting, purifying, infusing, combining or sawing factory operations |
| factory_active_lanes | Lanes that executed a processing step in the last factory update |
| boiler_rate | Last Thermoelectric Boiler water boil rate in mB/t, shared across casings |
| evaporation_formed | 1 for a formed thermal evaporation controller |
| machine_active | Machine's active flag, 0 or 1 |
| factory_lanes | Number of installed processing lanes |
| factory_partial | Lanes with positive progress, including stalled work |
| factory_usage | Last processing energy used by the factory, whole J/t |
| miner_active | Digital Miner active flag, 0 or 1 |
| upgrades | Installed upgrades, optionally restricted to a supported enum name such as SPEED or ENERGY |
| gas_stored | Gas stock across the handler's tanks, mB. Filter by Mekanism gas name such as oxygen |
| evaporation_height | Formed thermal evaporation plant height in blocks, via controller |
| evaporation_output | Formed controller's output tank stock in mB |
| energy_joules | Local strict energy storage, whole J, excluding matrix blocks |
| matrix_capacity_fe | Whole FE of capacity from the configured J to FE multiplier. Unavailable when Forge Energy is disabled |
| matrix_transfer | Maximum transfer rating in whole J/t |
| fusion_plasma, fusion_case | Current plasma and casing temperatures in whole kelvin. Requires Generators. Leave filter blank |
| fusion_fuel | Current D-T fuel tank contents in mB. Requires Generators. Leave filter blank |
| fusion_burning | Formed fusion reactor burning, 1 or 0. Requires Generators. Leave filter blank |
| turbine_flow | Formed Industrial Turbine steam processed in whole mB/t. Requires Generators. Leave filter blank |
| matrix_formed | 1 for a formed matrix. Unformed casings are unavailable |
| matrix_capacity (alias matrix_storage), matrix_energy | Capacity and stored energy including queued changes, whole J |
| matrix_input, matrix_output | Gross input and output on the matrix's last completed tick, whole J/t |
| matrix_cells, matrix_providers | Installed cells and providers |

Use `energy_stored` for local energy, a formed matrix casing or a valid Entangloporter frequency. Use `chemical_stock` with a gas name for a local or shared gas tank. Two linked Entangloporters tuned to one frequency contribute once. Use [transport tasks](../docs/TASKS.md#transport-objectives) to measure grid buffers, size and flow.

For `energy_joules` and `gas_stored`, links to Quantum Entangloporters, Universal Cables and Pressurized Tubes are unavailable. These blocks expose a remote buffer through multiple endpoints. Choose a machine, energy cube or gas tank instead. Local stock also excludes shared reactor and turbine endpoints. Use a matrix casing or port for dedicated matrix tasks.

Shared matrix readings count once per live structure even with multiple linked ports. A changed structure identity restarts a sustained task. Positive fractional joules round down. Invalid or unrepresentable values are unavailable. Circulation can satisfy gross flow goals. Flow, gas stock, activity and partial work cannot establish manufacture, completed recipes or sustained parallel work. For a production objective choose **Completed standalone smelting, enriching or crushing operations**, bind an Energized Smelter and set input to `minecraft:iron_ore`, output to `minecraft:iron_ingot` and count to 64. Leave recipe blank. Mekanism 9.8 lacks registered recipe IDs. Factory and standalone tasks verify consumption and insertion separately. QIO, SPS and fission are absent from Mekanism 9.8. See the [task matrix](../docs/COMPATIBILITY.md).

The Forge loading plugin checks the pinned item dispatch sites before wrapping them. Each original recipe runs once. The plugin counts running lanes from energy debit branches on both work and completion ticks. The temporary lane count resets each factory update. A different transformer replacing these sites can prevent readings. A changed binary requires revalidation.

## Developer notes

Run `./gradlew --max-workers=1 build` here using JDK 8. Supply the pinned binary core via `https://nstut.cloud/maven` or the staging override `-PquestweftMaven=file:///absolute/path/to/new-stage`. The build pins ForgeGradle 3.0.197, MCP stable 39 and [Mekanism KIzASRO5](https://modrinth.com/mod/mekanism/version/KIzASRO5). Use the reobfuscated main jar from `build/libs`.

The [upstream version-bump source](https://github.com/mekanism/Mekanism/tree/81ef5fb990829c39e54b31e0463f4c15b1b57c1d/src/main/java/mekanism) and release binary informed the probes. See TileEntityFactory.onUpdate, TileEntityDigitalMiner.onUpdate, IGasHandler.getTankInfo, TileEntityThermalEvaporationController.getActive and SynchronizedMatrixData.tick. The version-bump revision is not an exact release tag. The pinned binary SHA-256 is `17573e0c3b2ff9d071a719a06a84c8cd89ca26d1ea3bd7f6e9f3842c4df88ea1`. The dedicated fixture below covers selected machines. Client validation remains open.

For ForgeGradle development launches, the build selects the official Forge 2864 Side enum and applies FTBLib's access rules. The normal mod jar includes neither the Forge enum nor dependency access rules.

## Import the power and oxygen chapter

For a new FTB Quests v9 book, copy [chapters](examples/chapters) into `config/ftbquests/normal/` while the server is stopped. In an existing book, check IDs 00d11201 through 00d11205 for collisions, copy just the 00d11201 directory and append its quoted ID to the existing chapters index. Link a matrix port, an oxygen tank and an Energized Smelter. Hold 5,120 J for ten ticks, store 125 mB oxygen and smelt iron ore. The `gas_stored` and `chemical_stock` pickers use registered legacy gas names and localized labels.

For precision sawing, the operation filter still selects the primary result. A separate `questweft:item_production` task can select the byproduct. Only newly inserted units of a successful roll count. [Dedicated test and scope](../docs/evidence/1.12.2/README.md).

### Logistical throughput

Use `questweft_mekanism:transporter_insertions` on a linked logistical transporter to measure items accepted by inventories across its network over the last 20 completed ticks. Leave the filter empty. A threshold of 4 requires four accepted items in that window. The metric excludes predicted routes, blocked offers and stacks still in transit. Returned and circulating items can count again. Restart clears the window. See the [physical chest trial](../docs/evidence/1.12.2/transporter.txt).
