# Native energy transactions on Forge 1.20.1

Use the [base and Generators test profiles](mekanism.md#run-the-checks) with Questweft 0.0.1, Forge 47.4.21 and Mekanism 10.4.16.80. Link the machine itself and choose the core task `questweft:energy_consumption` or `questweft:energy_generation`. They accumulate whole FE from executed transactions. For instantaneous rates or stored energy use the [J and FE measurements](mekanism.md#power-and-safety).

## What counts

* Recipe consumption comes from the measured decrease in the attached `MachineEnergyContainer` around `CachedRecipe.useEnergy(int)`. Recipe availability checks, slot refills and cable charging happen outside that debit. The hook requires a container with a known owning machine. A lane's final debit and its first output use the same operation token. Factory lanes have separate cache objects. A single standalone monitor uses the machine identity for one server tick. Other operations finished in the same call remain separately creditable.
* Solar, wind, gas and heat generators use the accepted portion of `BasicEnergyContainer.insert` only when executed internally. The gas generator checks capacity with a simulation first. That check earns no credit. Heat uses the method named `simulate`, which **executes** its internal energy insertion. Each report checks the actual action. A full buffer, zero accepted energy or disabled FE conversion leaves the core counter unchanged.
* Mekanism applies its current FE conversion to the native FloatingLong value before truncating to whole FE per transaction. Very small conversions can round down to zero. The test changes the in-memory setting and reloads the cached factor. It temporarily flips the FE blacklist flag. For an installed pack follow the upstream instructions for server restarts.
* The generator test leaves only 10 J free in a full solar generator. It verifies that the native buffer fills after each trial and that a full buffer initially earns nothing. At 2.5 J/FE it earned four FE. At 5 J/FE it earned two FE. With FE disabled the next fill earned zero. The smelter took 200 debits of 50 J at the default rate for 4,000 FE. The same final operation produced one iron ingot for the already open goal and zero for the newly unlocked dependent. The next operation advanced them to two and one.

## Pinned implementation

The [Mekanism artifacts](../../UPSTREAM.md) can be inspected with Java 17 without launching Minecraft.

```sh
javap -p -c -classpath "$MEK" mekanism.api.recipes.cache.CachedRecipe
javap -p -c -classpath "$MEK:$GENERATORS" \
  mekanism.generators.common.tile.TileEntityHeatGenerator \
  mekanism.generators.common.tile.TileEntitySolarGenerator \
  mekanism.generators.common.tile.TileEntityWindGenerator \
  mekanism.generators.common.tile.TileEntityGasGenerator
```

In the 10.4.16.80 binaries the recipe uses a FloatingLong supplier and an energy container. Its energy consumer calls `extract` with EXECUTE and INTERNAL. The heat generator calls `insert` inside its heat simulation. The other three generators call it in `onUpdateServer`. The Generators profile exercises solar generation and loads the four hooks. Wind, gas and heat generation have no separate live production trials here. Reactor and turbine measurements remain separate from these standalone generator counters.

## Optional module diagnostics

Without Generators, Forge's Mixin 0.8.5 logs four `Error loading class` warnings for the optional solar, wind, gas and heat generator tiles. The mixins use `@Pseudo`. The debug log then records `Skipping virtual target` for those four absent classes. See the [load and transaction capture](energy.log.txt). These messages do not require adding Generators to a base-only installation. Other missing classes or injection failures require separate investigation.

## Replayed editor settings and server assertions

The [raw editor tag](edited-sps.snbt) came from the native client running the adapter built for 3bfa866. The server fixture read that file in the base profile and called the FTB save routine before supplying power. The [saved chapter](saved-sps-chapter.snbt) records task `000000000000F95A` with the same Linked scope, 1,000 target, empty input and recipe, and output `mekanism:antimatter`. The elected master received credit for 1,000 mB polonium consumed and one native unit of antimatter produced. Output progress stayed at 1/1,000 through withdrawal, idle and reformation. The rival stayed at zero.

The [capture](energy.log.txt) contains the two server profiles, the saved file hashes and the normal reobfuscated build on top of 3bfa866. Both used the ForgeGradle development classpath with fresh compiled project classes. The matching build passed 20 JVM tests and produced a 0.0.1 runtime jar with the MIT license, 31 registered mixins and nested MixinExtras 0.4.1. It contained no acceptance classes.

* With Generators installed, all seven GameTests passed including the solar capacity and conversion trials and the smelter unlock regression.
* Without Generators, all four passed. This run included the additional parallel and third-operation checks. A basic factory ran two lanes concurrently with the third output slot full. The owner received 8,000 FE and two ingots of progress before freeing the blocked lane. That lane then finished, bringing the total to three ingots.
* The smelter recorded 4,000 FE for the first ingot at 2.5 J/FE and another 2,000 FE for the second at 5 J/FE. Disabling FE left that total at 6,000 and the machine still produced its third ingot. Open and dependent item objectives finished at three and two respectively.
