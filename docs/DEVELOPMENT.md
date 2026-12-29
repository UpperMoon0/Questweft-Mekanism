# Development

Use Java 21 with the Gradle wrapper. The build resolves the core from the NsTut Maven repository by default. To use an already published local core binary, set `-PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1`. The integration never compiles core sources.

```sh
./gradlew :neoforge-1.21.1:build
./gradlew :neoforge-1.21.1:runGameTestServer -Pacceptance
./gradlew :neoforge-1.21.1:runGameTestServer -Pacceptance -PwithGenerators
```

The Gradle task checks the current server log for 16 passing tests without Generators and 19 with it because a loader crash can return a zero exit code. Keep the core artifact immutable for the duration of each launch. The standalone fixture feeds an unpowered Energized Smelter, then supplies power, checks the committed input and output event and extracts the resulting ingot. The QIO fixture assigns and removes real private frequencies on two drive arrays. It simulates storage, inserts 64 iron ingots, removes 10 and reinstalls the drive to check the remaining 54. The matrix fixture builds a 4×3×3 casing with two ports, one cell and one provider, simulates a charge, inserts 8,192 J, extracts 3,072 J, verifies 5,120 J through both ports and removes a casing. The chemical tank fixture checks stock, filtering and stale readings. The factory fixture checks FTB task registration, powers a basic smelting factory with two independent inputs, checks active lanes and energy use, then interrupts power. It restores power and checks that two distinct completed operations reach the core and produce two iron ingots. Run both variants to validate optional class loading. Jar generation is disabled under the acceptance flag. Repeat the normal build without acceptance flags before packaging.

The default artifact is `dev.nstut.questweft:questweft_mekanism-neoforge-1.21.1:0.0.1`. Keep mod_version and core_version independent. Test the distributed jar with the matching core and FTB dependencies on a dedicated server and client before promoting it.

## Extending the integration

Register probes from the common setup queue. Resolve the current frequency and formed multiblock for each reading. Never retain block entities, inspect unloaded chunks or mutate machine inventories in a probe. Return -1 for an unavailable reading. All optional Generators class references belong in GeneratorMetrics.

Use the four-argument Metrics.register overload for shared readings. The resolver returns the live InventoryFrequency, QIOFrequency or MultiblockData object for reference comparison. A name alone would merge private frequencies across owners. A position alone would double-count separate ports. Never store an identity across server ticks. Resolve the whole formed matrix for an internal cell as well, so a port and a cell expose the same amount when their identities coincide.

The mixin accessor reads TileEntityFactory.activeStates and processInfoSlots. A separate mixin wraps the construction of cached smelting, enriching and crushing recipes. The delegated input and output handlers verify consumption and insertion before recording a completion. The recipe index follows upstream immutable recipe lists, including synthetic smelting IDs, and clears on server stop. The pinned upstream resets an inactive lane each server update and computes its overall active flag after all lane updates. Preserve this behavior when updating the pin and rerun the powered and stalled factory checks. A nonzero progress bar alone can be stale.

For each example in examples/tasks.snbt, copy one task into a separate quest using unique IDs. Bind the corresponding machine before evaluating that quest. Fusion requires Generators. Verify maximum and exact comparisons with both an invalid filter and an empty valid container. Confirm the former cannot satisfy the objective. Test the same target across unload, replacement and restart.

## 0.0.1 validation record

Run `python3 tests/check_task_matrix.py` at the repository root to compare the documented task IDs and counts with all four English editor catalogs. This check detects missing labels and stale compatibility claims. The JVM tests also check the pinned binary signatures, including optional Generators on 1.12.2.

The NeoForge 21.1.240 build on Java 21 used the local Maven publication of Questweft 0.0.1, Mekanism 10.7.20.86 and the FTB versions listed in the README. Seventeen JUnit tests passed on this target. The three Forge suites passed 7, 16 and 17 tests in ascending Minecraft version order. These include ASM checks against the actual Mekanism jar for the accessor fields, recipe constructor call and input/output invocation order.

The chemical tank and smelting GameTests passed in separate runs with and without Mekanism Generators 10.7.20.86. The chemical tank test replaced hydrogen with oxygen and checked exact readings and invalid filters. The smelting test ran two independent raw iron inputs, stopped the machine mid-process and restored power. The factory made two ingots and emitted two distinct events at the Questweft processing API. It also confirmed that the fusion task registered only when Generators was loaded.

All 19 GameTests passed with Generators. A topology fixture placed three cables, three tubes and three logistical transporters, checked network types and identities, broke the middle cable and reconnected the two isolated segments. A second fixture filled a two-pipe network with 250 mB of water. Filling the buffer left the output at zero, the next distribution pass moved 250 mB into a real tank and idle ticks cleared the flow reading. These tests observe Mekanism server state through the registered identity resolvers. No client or legacy pack is involved.

The first ten, including infusion, also passed without Generators before the combining and sawing fixtures were added. The new combining and sawing fixtures each use a standalone machine and two factory lanes. They check three packed mud from three wheat and three mud, and eighteen planks from three oak logs. The sawing fixture checks the guaranteed yield independently of the random sawdust roll. The infusion test powers a Metallurgic Infuser and two lanes of a Basic Infusing Factory. It checks the registered recipe, one standalone operation, two factory operations and three produced alloys. Two Quantum Entangloporters shared a frequency for both energy and chemicals. Switching owners separated the readings and removing the frequency invalidated the old endpoint. The standalone smelter fixture recorded exactly one operation after power was supplied and no further operations when extracting the finished ingot. Two QIO drive arrays shared a frequency and then selected private frequencies with the same name but different owners. Removing a frequency invalidated its reading. Two induction ports and an internal cell reported the same formed matrix identity. The fixture checks cell and provider counts, the transfer rating and the empty charge. Removing a casing invalidated the matrix. These fixtures verify the integration's registered identity functions. The core handles combining the readings into team progress.

The chemical order fixture powers a Chemical Oxidizer and a Chemical Crystallizer on the same server. It checks the core quantity entry point for 10 mB of carbon produced from coal, 200 mB of clean iron slurry consumed and one iron crystal produced. The machines remain unpowered initially. Removing the outputs must leave those totals unchanged.

The SPS fixture constructs a seven-block-wide shell with a port and coil. It waits for master election, verifies that polonium alone yields no antimatter, supplies coil energy and observes 1,000 mB of polonium become 1 mB of antimatter. It checks the production window and tears down the frame. The boiler and evaporation fixtures supply water and heat and check steam and brine. The iron fixture transfers a single clump through a powered Crusher, Enrichment Chamber and Energized Smelter. It verifies the three committed input/output pairs at the processing API.

With Generators installed, the server builds a fission reactor with two fuel assemblies and a control rod. It supplies coolant and five units of fissile fuel, observes burning at one unit per tick and checks five units of waste after depletion. The fusion fixture fills a hohlraum and supplies a 2 GJ ignition pulse. The turbine fixture installs six blades, a coil, condensers and a vent, supplies 10,000 mB of steam and checks generation. Each fixture breaks a required component and verifies the invalidated structure no longer supplies a shared reading.

The server places ordinary blocks, supplies test inputs and energy through machine APIs and waits for Mekanism's own formation and processing ticks. These are automated server tests with controlled resources. They do not exercise manual placement, player-facing quest credit, multiplayer synchronization or the graphical editor.

## Forge acceptance profiles

Run the project from the version directory, with Questweft 0.0.1 available in the configured Maven repository. Use the dependency versions listed in the corresponding README. Run acceptance in an isolated development directory. A successful launch alone is insufficient.

| Version | Invocation | Expected evidence |
| --- | --- | --- |
| Forge 1.20.1 · Mekanism 10.4.16.80 | `../gradlew runGameTestServer -Pacceptance` | 4 required tests passed |
| Forge 1.20.1 with matching Generators | `../gradlew runGameTestServer -Pacceptance -PwithGenerators` | 7 required tests passed |
| Forge 1.16.5 · Mekanism 10.1.2.457 | `../gradlew runClient -Pacceptance` | `QUESTWEFT_STRUCTURES_16_OK` |

On Forge 1.20.1 the four structures are the SPS, evaporation plant, boiler and Induction Matrix. The optional three tests are fission, fusion and turbine. The matrix test replaces the broken casing, reads the remaining charge and checks both ports resolve to the same reformed structure.

Forge 47.4.21, Java 17, Mekanism and Generators 10.4.16.80, Questweft 0.0.1 and the pinned FTB dependencies passed all seven required tests at `10c2972`. The run reused the ForgeGradle game command and compiled classes in a fresh flat world. The profile now seeds flat terrain under `build/structure-acceptance` to avoid generating normal terrain and ore veins before testing. The log in `logs/latest.log` under that directory must contain `All 7 required tests passed` with Generators. The matrix retained 5,120 J on reformation. Boiler, evaporation, turbine, fission, fusion and SPS each passed both operation and invalidation checks.

For Forge 1.16.5, run the development client on a desktop or a software-rendered X display with a Java 8 toolchain. The acceptance profile creates a new flat save, starts its integrated server and places the four structures above the spawn point. It exits after 170 test ticks. Require the completion marker in the client log. Check for an assertion and retain the world for investigation if the marker is missing. Never publish the acceptance profile.

The mapped Forge 36.2.42 development client (Java 8, Mekanism 10.1.2.457, Questweft 0.0.1, FTB Quests 1605.3.7-build.199) passed all four scenarios using the compiled acceptance fixture and an integrated server under a software-rendered client. The run produced `QUESTWEFT_STRUCTURES_16_OK`, saved the world and exited with status 0. The two matrix ports resolved to one identity after charging, discharging, breaking and rebuilding the casing. The internal cell remained excluded and 5,120 J remained. The SPS converted polonium into antimatter, the boiler made steam and the evaporation plant made brine. All three ceased reporting a formed structure after a shell breach. See the [10.1 teardown caveat](UPSTREAM.md#forge-1165-details).
