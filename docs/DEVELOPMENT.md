# Development

Use Java 21 with the Gradle wrapper. The build resolves the core from the NsTut Maven repository by default. To use an already published local core binary, set `-PquestweftMaven=file://$HOME/.m2/repository`. The integration never compiles core sources.

```sh
./gradlew :neoforge-1.21.1:build
./gradlew :neoforge-1.21.1:runGameTestServer -Pacceptance
./gradlew :neoforge-1.21.1:runGameTestServer -Pacceptance -PwithGenerators
```

The Gradle task checks the current server log for all fourteen passing tests because a loader crash can return a zero exit code. Keep the core artifact immutable for the duration of each launch. The standalone fixture feeds an unpowered Energized Smelter, then supplies power, checks the committed input and output event and extracts the resulting ingot. The QIO fixture assigns and removes real private frequencies on two drive arrays. The matrix fixture builds a 4×3×3 casing with two ports, one cell and one provider, then removes a casing. The chemical tank fixture checks stock, filtering and stale readings. The factory fixture checks FTB task registration, powers a basic smelting factory with two independent inputs, checks active lanes and energy use, then interrupts power. It restores power and checks that two distinct completed operations reach the core and produce two iron ingots. Run both variants to validate optional class loading. Jar generation is disabled under the acceptance flag. Repeat the normal build without acceptance flags before packaging.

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

All fourteen GameTests passed with Generators. A topology fixture placed three cables, three tubes and three logistical transporters, checked network types and identities, broke the middle cable and reconnected the two isolated segments. A second fixture filled a two-pipe network with 250 mB of water. Filling the buffer left the output at zero, the next distribution pass moved 250 mB into a real tank and idle ticks cleared the flow reading. These tests observe Mekanism server state through the registered identity resolvers. No client or legacy pack is involved.

The first ten, including infusion, also passed without Generators before the combining and sawing fixtures were added. The new combining and sawing fixtures each use a standalone machine and two factory lanes. They check three packed mud from three wheat and three mud, and eighteen planks from three oak logs. The sawing fixture checks the guaranteed yield independently of the random sawdust roll. The infusion test powers a Metallurgic Infuser and two lanes of a Basic Infusing Factory. It checks the registered recipe, one standalone operation, two factory operations and three produced alloys. Two Quantum Entangloporters shared a frequency for both energy and chemicals. Switching owners separated the readings and removing the frequency invalidated the old endpoint. The standalone smelter fixture recorded exactly one operation after power was supplied and no further operations when extracting the finished ingot. Two QIO drive arrays shared a frequency and then selected private frequencies with the same name but different owners. Removing a frequency invalidated its reading. Two induction ports and an internal cell reported the same formed matrix identity. The fixture checks cell and provider counts, the transfer rating and the empty charge. Removing a casing invalidated the matrix. These fixtures verify the integration's registered identity functions. The core handles combining the readings into team progress.

The chemical order fixture powers a Chemical Oxidizer and a Chemical Crystallizer on the same server. It checks the core quantity entry point for 10 mB of carbon produced from coal, 200 mB of clean iron slurry consumed and one iron crystal produced. The machines remain unpowered initially. Removing the outputs must leave those totals unchanged.

The SPS fixture constructs real SPS multiblock data on a casing and forces formation in the test. After a warm-up using actual server ticks, it invokes the pinned private reaction with an oversized request, empties the output tank and checks the measured input and output. The fixture passes the measured quantities directly to the SPS publisher, checks the events in the reaction tick and rejects stale events in the next tick. This isolates the reaction from master election, coil charging and automatic ejection. The iron fixture transfers a single clump through a powered Crusher, Enrichment Chamber and Energized Smelter. It verifies the three committed input/output pairs at the processing API.

This test suite does not cover player-facing quest credit, multiplayer synchronization, formed reactor operation or the graphical editor. Keep those as pack acceptance gates.
