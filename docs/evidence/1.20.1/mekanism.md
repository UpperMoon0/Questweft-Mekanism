# Mekanism objectives on Forge 1.20.1

## #2 · Configuring the new tasks

Use the `questweft_mekanism:` namespace with the matching 0.0.1 core. For the examples below choose Linked scope and bind each source to its team.

| Task | Source and example |
|---|---|
| `factory_output`, `machine_output` | Link a smelting factory or standalone machine. Set output to `minecraft:iron_ingot` and count to 4. The item count uses the same commit token as the corresponding processing task, including concurrent lanes. Hybrid recipes measure primary output only. |
| `energy_input` | Machine with native energy storage. Reads Mekanism's last energy received, whole J/t. Configured consumption and generated power are different measurements. |
| `qio_import`, `qio_export` | Link the importer and exporter. Select `minecraft:iron_ingot` and count 12. Imports compare actual extraction to QIO acceptance. Exports compare the accepted amount per type against the drive debit. |
| `transporter_delivery` | Link the final logistical transporter. Count 5 iron ingots. Only the destination insertion response counts. Intermediate hops, blocked attempts and returns home are excluded. |
| `miner_output` | Link the Digital Miner. Measure drops inserted immediately into the miner's main slots after block replacement. Later overflow recovery is excluded. |
| `slurry_used`, `slurry_cleaned` | Link a Chemical Washer. Select `mekanism:dirty_iron` for consumption and `mekanism:clean_iron` for production, count 32 mB each. The pinned iron recipe also consumes 160 mB water. |
| `pigment_extracted` | Link a Pigment Extractor. Use `minecraft:red_dye` as the input and `mekanism:red` for 256 mB of pigment. |

`chemical_stock` accepts an unambiguous registry name like `mekanism:polonium`. Prefix an ambiguous ID with `gas/`, `infusion/`, `pigment/` or `slurry/`. Explicit qualification also works for a unique stock filter. Chemical operation output filters use the canonical ID, qualified only for collisions. The picker omits empty registry sentinels. Repeated movement can advance separate import and export objectives. These are transport measurements and cannot establish ore provenance.

With Generators installed on both sides, a formed structure shares one identity across ports. New readings include fusion deuterium, tritium, cooling water, steam and the configured injection rate. Fission exposes water, gas coolant, heated coolant and whole kelvin. The turbine reports steam and condensate stocks plus Mekanism's native generation rate in whole J/t. All stocks are in mB. The [pinned binary references](../../UPSTREAM.md) identify the base and Generators artifacts. The [hook checks](../../../forge-1.20.1/src/test/java/dev/nstut/questweft/mekanism/HookCompatibilityTest.java) check the transaction boundaries in the resolved artifact.

## #3 · Reproduction

Base revision d3de723 plus the Forge changes in this evidence commit. Minecraft 1.20.1, Forge 47.4.21, Java 17, Mekanism 10.4.16.80, optional matching Generators, Architectury 9.2.14, FTB Library 2001.2.13, Teams 2001.3.2, Quests 2001.4.22 and MixinExtras 0.4.1. Use a disposable flat world per profile with the EULA accepted. Set REPO to the local Maven repository URI of the matching core.

### Import the workshop

Copy [weft_iron.snbt](examples/chapters/weft_iron.snbt) into `config/ftbquests/quests/chapters/` before starting the server. Back up your quests first. Check that IDs starting with `5D200100000000` are free. Bind a Chemical Washer to your team. Supply 32 mB dirty iron and 160 mB water, then one mB dirty iron and five mB water. The last operation of the first order unlocks the second quest. Its output counter starts at zero.

### Run the checks

Use a fresh checkout for acceptance. The release profile includes Jar-in-Jar metadata under `META-INF/jarjar` and nests MixinExtras at packaging time. In the unpacked GameTest profile Forge cannot locate the nested JAR. MixinExtras already loads as a development dependency. These commands set aside only **generated** packaging metadata and restore it after the test. Leave the tracked metadata in place. Run each profile with an empty disposable working directory.

```sh
set -eu
run_profile() (
  wd=forge-1.20.1/build/structure-acceptance
  if test -e "$wd"; then mv "$wd" "$wd-$(date +%s)"; fi
  mkdir -p "$wd/config/ftbquests/quests/chapters"
  cp docs/evidence/1.20.1/examples/chapters/weft_iron.snbt "$wd/config/ftbquests/quests/chapters/"
  cp docs/evidence/1.20.1/edited-sps.snbt "$wd/"
  # Only after accepting the Minecraft EULA
  echo eula=true > "$wd/eula.txt"
  ./gradlew -p forge-1.20.1 -PquestweftMaven="$REPO" --max-workers=2 -Pacceptance "$@" processResources
  meta=forge-1.20.1/build/resources/main/META-INF/jarjar/metadata.json
  if test -f "$meta"; then
    mv "$meta" "$meta.saved"
    trap 'mv "$meta.saved" "$meta"' EXIT
  fi
  ./gradlew -p forge-1.20.1 -PquestweftMaven="$REPO" --max-workers=2 \
    -Pacceptance "$@" test runGameTestServer -x downloadAssets -x processResources
)
run_profile
run_profile -PwithGenerators
```

The [initial seven structure tests](structures.log.txt) measured 20 mB/t turbine flow and 28 J/t generation. Five mB fissile fuel became five mB waste and the reactor stopped burning. The short burn left 10,000 mB water and zero steam, so the test establishes the coolant balance only. Fusion consumed the filled hohlraum and stopped without fuel. The matrix retained 5,120 J across frame damage and repair. Boiler, evaporation and SPS lost their measurements after dismantling. A QIO drive retained 54 of the original 64 ingots after extracting 10 and reinstalling the drive. Separate owners using the same private frequency name retained distinct identities.

## Operation boundaries

The pinned Forge `ItemStackToItemStackRecipe` exposes `getId()`. The handler captures the ID when the factory or electric machine creates its cached recipe. This preserves the identity of a batch even if a reload replaces the manager's recipe list before the output commits. Slot deltas still have to match the declared inputs and outputs. Each lane gives one operation token to its batch task, quantity task and core production event. Separate operations on a speed-upgraded lane receive independent tokens.

The Chemical Washer uses one token for the dirty slurry consumed and the clean slurry produced. A task unlocked by the consumption must wait for the next wash. The same grouping applies to paired SPS counters and to crystallizer consumption and item events. QIO, transport and pump measurements count transfers. Repeated external movement can therefore advance separate orders.

Unverified scenarios include a live Digital Miner excavation, a continuous spent-waste-to-antimatter chain, sustained high-temperature reactor operation, a transporter crossing an unloaded chunk and recovery of the QIO path across a complete server restart. The structure tests use placed blocks and direct tank or slot setup in a disposable world.

The [base profile](transactions.log.txt) passed all four GameTests with Generators absent. One raw iron produced one smelter operation and one ingot. A blocked QIO exporter moved nothing, then delivered the 12 imported ingots after clearance. The transporter pair delivered five ingots after its blocked attempt. A red dye yielded 256 mB pigment. The imported chapter progressed from 32/0 to 32/1 as the open clean slurry counter went from 32 to 33. Rival credits stayed at zero. The regular build passed 19 JUnit checks.

The [matching Generators profile](generators.log.txt) repeated the imported workshop, transfer and chemical checks on the same Forge sources as `d9aaed5` and passed all seven GameTests. This profile used an independent flat world and the same staged core as the base profile.

## Supported filters on stored and synced tasks

Use a matching Forge 1.20.1 core with `EditorRules.noRecipe`. Providers register filter support during common setup. Older chapters with unsupported selectors can leave an otherwise valid objective permanently at zero. On loading NBT and receiving a task packet, the core clears selectors which the corresponding event cannot supply. The editor hides the same fields. Keep a backup before saving an older chapter.

| Objective | Recipe selector | Item input selector |
|---|---|---|
| `chemical_production`, `pigment_extracted` | Cleared | Retained for the observed oxidizer or extractor input |
| `chemical_consumption`, `slurry_used`, `slurry_cleaned`, `sps_polonium_consumed`, `sps_antimatter_produced` | Cleared | Cleared because these events report tank changes |
| `qio_import`, `qio_export`, `transporter_delivery` | Cleared | Retained for the moved item |
| `miner_output` | Cleared | Cleared because drops provide no consumed item |
| `machine_processing`, `factory_processing` | Retained | Retained |

The [live filter fixture](../../../forge-1.20.1/src/acceptance/java/dev/nstut/questweft/mekanism/TransferChecks.java) reads obsolete fields from NBT and again from a processing-task packet. It checks all 11 affected IDs, keeps the configured output and count, and checks a normal machine control. It then runs the washer with an obsolete recipe and stone input selector, and the pigment extractor with an obsolete recipe and a valid dye selector.

The [filter regression run](filters.log.txt) passed 7/7 GameTests with Generators. All 11 providers passed NBT and packet checks. The washer and extractor still produced 32 mB clean slurry and 256 mB red pigment after reading the stale fields. The standalone smelter and both imported quests also passed. The production build passed all 19 unit tests.

## Digital Miner and generator repairs

The [expanded generator run](repair.log.txt) used the Forge 1.20.1 source changes in this commit on top of 4068744. Use the Generators profile above with the matching 0.0.1 core. The capture reused the ForgeGradle launch arguments, fresh compiled classes and an independent disposable flat world. All seven tests passed.

* A Digital Miner searched one layer for a gold block using its item filter. Before power the block was intact and credit was zero. After power the target was air, the main inventory held one block, the owner received one unit and the rival received zero.
* Fission used a two-assembly reactor with 100 mB fissile fuel at 1 mB/t. The test stopped it under load for 12 ticks, checked that fuel remained and damage was zero, then restarted it. The final inventory contained 100 mB waste and 200,000 mB heated coolant from 200,000 mB water. The reactor reformed with the same waste and reported native boil efficiency 1.0.
* Fusion ignited with a filled hohlraum, 64 mB each of deuterium and tritium and an injection rate of 4. Both fuels fell to 20 mB while burning. All 5,000 mB water became steam. Fuel depletion stopped the reactor. Repair restored a cold measurement.
* The six-blade turbine, boiler, evaporation plant and SPS lost their measurement on breakage and recovered after repair. The boiler retained 1,000 mB steam and the evaporation plant retained 1,000 mB brine. The SPS production window returned to zero. The turbine, fission and boiler fixtures also remove and replace a casing after restoring their interior. With interior replacement alone, the initial trial failed all three repair checks. These checks use native block formation with test-supplied tank contents and ignition energy.

## Forge 1.20.1 review corrections

The [crossing restart](transit.md) and [optional Generators removal and restoration](generator-restore.md) use dedicated offline processes. The GameTests below use the same Forge and Mekanism versions as the profile above. The normal 0.0.1 build on the matching core with `Processing.recordBatch`, `Processing.registerChemical` and `EditorRules.chemicalOutput` passed 19 JVM tests. The acceptance sources stay out of the production jar.

### Chemical selectors and evidence

All seven chemical counters register chemical output rules. Each selector uses the applicable Mekanism registry. The SPS accepts only `mekanism:polonium` for consumption and `mekanism:antimatter` for production. Neither takes an item input or recipe. A generic processing record with an antimatter pellet, a pellet ID submitted as a chemical and a different gas all left an unfiltered SPS task at zero. A corrected same-token report of two units followed by a duplicate left it at two. The test deletes that diagnostic task before conversion. The shared empty ID across the four registries is rejected in both qualified and unqualified form.

Link the elected SPS master. The block-built coil started with 1,000 mB of polonium and no power. The test saved and read the typed tasks, supplied power and removed the single native unit of antimatter. The counters retained 1,000 consumed and one produced after idling, loss of formation and repair. Rival progress remained zero. For a client-authored objective, place its serialized output task tag in `edited-sps.snbt` in the GameTest working directory before launch. The [captured editor tag](edited-sps.snbt) specifies count 1,000, Linked scope and the canonical antimatter output. The script above copies the literal output of the native menu into each disposable test directory.

### Ore and waste processing

* The purification chamber accepted iron ore and delivered three iron clumps. Its oxygen usage varies. The check sums only accepted tank refills and compares that total minus remaining stock to the owner's recorded consumption, once before item output and once after completion.
* Ten units of redstone infusion plus one iron ingot produced one infused alloy. The debit is measured around the cached recipe's `useResources` or `finishProcessing` call. A shared factory tank is sampled only within the lane's call. Multiple candidate tanks are left unattributed.
* The isotopic centrifuge and solar neutron activator took 100 mB nuclear waste each. They made 10 mB plutonium and 10 mB polonium respectively. The pressurized reaction chamber waited at 990 mB plutonium with 1,000 mB water and fluorite dust. The fixture transferred the centrifuge's 10 mB into the chamber. Only the committed conversion credited 1,000 mB plutonium consumed and 1,000 mB spent nuclear waste produced. The chamber also contained a plutonium pellet.
* The [pinned Mekanism binary](../../UPSTREAM.md) provides the recipes under `data/mekanism/recipes/processing/iron/clump/from_ore.json` and `processing/lategame/{plutonium,polonium,plutonium_pellet/from_reaction}.json`. The tests seed waste, reactor fuel and SPS feed independently. They establish the measured stages, without claiming a continuous reactor-to-SPS pipe route or origin tracking through intermediate inventories.

See also [executed energy transactions](energy.md) for core counter semantics.

### Power and safety

Select the appropriate source and omit the filter for multiblocks. The following readings came from the actual registered task probes. The test changed the config-backed rate and invalidated the inverse-conversion cache. It temporarily set the native FE blacklist flag and then restored both values. This checks the read path. For a real pack follow Mekanism's restart requirement for disabling FE integration.

| Task | Native J or J/t | FE at 2.5 J/FE | FE at 5 J/FE | FE disabled |
|---|---:|---:|---:|---|
| `energy_input_fe` | 1000 | 400 | 200 | unavailable |
| `matrix_energy_fe` | 8192 | 3276 | 1638 | unavailable |
| `turbine_power_fe` | 28 | 11 | 5 | unavailable |

The fission probe `fission_boil_efficiency` reported 10,000 basis points at native efficiency 1.0. The binary `fission_forced_shutdown` reported zero during an undamaged burn. The reactor was stopped by its controls. No damage or emergency shutdown was induced.

### Digital Miner batches

The [Generators profile](batch-review.log.txt) passed seven tests, including two consecutive vanilla potted dandelions. Each block yielded one flower and one pot. A wildcard task with target one finished on the first block. Its dependent stayed at zero, an open task reached two and a flower-only task reached one. After the second block the totals were two, four and two respectively. The rival remained at zero. The native miner required an energy refill during each subsequent mining interval. A separate insertion-level test invoked its actual `add(List)` against 26 full slots and one stack of 63 flowers. Of five offered items only one was credited. Making space for the overflow produced no extra credit.

In Mekanism 10.4.16.80, `TileEntityDigitalMiner.tryMineBlock` calls `add(List)` once after replacement. The adapter collects accepted amounts inside that invocation only and submits them as one batch. Overflow retries follow another path. QIO debits, QIO imports and final transporter delivery each concern one item type per committed transfer. Machine and factory processing, primary output and item production share a token for each completed operation.
