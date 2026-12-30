# Gas, slurry and infusion commits on Forge 1.12.2

[Dedicated-server observations](trial.txt) use Forge 14.23.5.2864, Zulu 8u514, Mekanism 9.8.3 build KIzASRO5 and the MIT 0.0.1 candidates shown by hash. The adapter passed 14 tests. ChemicalTransformerTest reads the pinned tile classes and checks the exact number and placement of recipe and consumption hooks. Transforming an already transformed class is a no-op.

## What the server proved

The [trial](../../../../tools/forge-1.12.2/gas/GasTrial.java) runs four bound machines on an offline disposable server. It fills power each tick without shortening recipe duration. Every tick, it compares task totals against changes in actual gas tanks and infusion storage. Rival credits and an unrelated oxygen production task remain zero.

* A purification recipe using a brick produces a stick. The purifier draws 170 mB of oxygen in this run. The completing tick goes from 166 to 170. The test compares observed deltas each tick because the gas cost varies.
* A metallurgic recipe using a clay ball spends six carbon units and produces an apple. The separate infusion_consumption task uses the infusion registry for its filter. The fixture registers both item recipes before inserting inputs.
* Default iron ore dissolution spends 125 mB sulfuric acid and produces 1,000 mB of dirty iron. The fixture moves the actual output into the washer, which converts 101 mB into clean iron. Transferring gas alone gives no credit. A quest gated on first dirty-iron consumption counts 100 of those 101 mB. Its already-open sibling counts all 101. This demonstrates the observed stage relationship. Loose gas does not preserve a unique ore identity after mixing.

## Pinned implementation

Inspect the mapped Ce6I4WUE-KIzASRO5 jar with javap -p -c. Under mekanism.common, recipe.machines.AdvancedMachineRecipe.operate calls AdvancedMachineInput.useSecondary with execution enabled at offset 28. The input method calls GasTank.draw at offset 22. The tile also draws gas in tile.prefab.TileEntityAdvancedElectricMachine.onUpdate at 145 or tile.TileEntityFactory.onUpdate at 425 or 494, one branch per executing lane. The hook combines the actual completing recipe delta with its subsequent draw before reporting. Item progress and that debit share an operation token. Extracting gas from a tank via drawGas has no recipe hook.

TileEntityChemicalDissolutionChamber.onUpdate calls minorOperate at 242 and can call operate at 273. Its reagent and ore output share the update token. TileEntityChemicalWasher.operate passes both GasTanks and a water tank to WasherRecipe.operate. The clean and dirty measurements share one transaction. The pinned jar contains 54 class paths matching gas, 25 matching infuse and none matching pigment or slurry, case insensitive. Ore slurry uses the registered iron and cleanIron gases here. There is no separate pigment registry or pigment machine in this build.

The dedicated trace covers single machines. Factory gas and infusion dispatch have bytecode tests. This trace does not exercise every factory tier, every chemical recipe or general end-to-end ore provenance.

## Reproduce

Use the [miner trial prerequisites](../miner/README.md) with a matching core that supports infusion_consumption. Reserve port 25774 on loopback.

```bash
(cd forge-1.12.2 && bash gradlew --offline --no-daemon --max-workers=1 -PquestweftMaven="file://$CORE_MAVEN" build)
bash tools/forge-1.12.2/gas/run.sh
```
