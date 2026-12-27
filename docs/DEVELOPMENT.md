# Development

Use Java 21 with the Gradle wrapper. The build resolves the core from the NsTut Maven repository by default. To use an already published local core binary, set `-PquestweftMaven=file://$HOME/.m2/repository`. The integration never compiles core sources.

```sh
./gradlew :neoforge-1.21.1:build
./gradlew :neoforge-1.21.1:runGameTestServer -Pacceptance
./gradlew :neoforge-1.21.1:runGameTestServer -Pacceptance -PwithGenerators
```

The Gradle task checks the current server log for both passing tests because a loader crash can return a zero exit code. Keep the core artifact immutable for the duration of each launch. The chemical tank fixture checks stock, filtering and stale readings. The factory fixture checks FTB task registration, powers a basic smelting factory with two independent inputs, checks active lanes and energy use, then interrupts power. It restores power and checks that two distinct completed operations reach the core and produce two iron ingots. Run both variants to validate optional class loading. Jar generation is disabled under the acceptance flag. Repeat the normal build without acceptance flags before packaging.

The default artifact is `dev.nstut.questweft:questweft_mekanism-neoforge-1.21.1:0.0.1`. Keep mod_version and core_version independent. Test the distributed jar with the matching core and FTB dependencies on a dedicated server and client before promoting it.

## Extending the integration

Register probes from the common setup queue. Resolve the current frequency and formed multiblock for each reading. Never retain block entities, inspect unloaded chunks or mutate machine inventories in a probe. Return -1 for an unavailable reading. All optional Generators class references belong in GeneratorMetrics.

The mixin accessor reads TileEntityFactory.activeStates and processInfoSlots. A separate mixin wraps the construction of cached smelting, enriching and crushing recipes. The delegated input and output handlers verify consumption and insertion before recording a completion. The recipe index follows upstream immutable recipe lists, including synthetic smelting IDs, and clears on server stop. The pinned upstream resets an inactive lane each server update and computes its overall active flag after all lane updates. Preserve this behavior when updating the pin and rerun the powered and stalled factory checks. A nonzero progress bar alone can be stale.

For each example in examples/tasks.snbt, copy one task into a separate quest using unique IDs. Bind the corresponding machine before evaluating that quest. Fusion requires Generators. Verify maximum and exact comparisons with both an invalid filter and an empty valid container. Confirm the former cannot satisfy the objective. Test the same target across unload, replacement and restart.

## 0.0.1 validation record

The NeoForge 21.1.240 build on Java 21 used the local Maven publication of Questweft 0.0.1, Mekanism 10.7.20.86 and the FTB versions listed in the README. Seven JUnit tests passed, including three ASM checks against the actual Mekanism jar for the accessor fields, recipe constructor call and input/output invocation order.

Both NeoForge GameTests passed in separate runs with and without Mekanism Generators 10.7.20.86. The chemical tank test replaced hydrogen with oxygen and checked exact readings and invalid filters. The smelting test ran two independent raw iron inputs, stopped the machine mid-process and restored power. The factory made two ingots and emitted two distinct events at the Questweft processing API. It also confirmed that the fusion task registered only when Generators was loaded.

This test suite does not cover player-facing quest credit, multiplayer synchronization, formed reactor operation or the graphical editor. Keep those as pack acceptance gates.
