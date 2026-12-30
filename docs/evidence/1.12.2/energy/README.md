# Accounting for machine costs and generator additions on Forge 1.12.2

[The server fixture](../../../../tools/forge-1.12.2/energy/PowerTrial.java) binds a metallurgic infuser and bio-generator to one FTB team. It registers an infusion using six carbon units. It compares native joule measurements with stored energy on every tick, calculates FE from the physical change and compares both core energy task totals. The infuser is refilled directly outside its processing step. The generator starts 12 J below capacity, stays full for a tick and then is emptied directly. Those test writes must give no credit. A rival team and a task gated by the infusion operation must remain at zero.

## Where the measurements come from

Inspect the pinned mapped Mekanism 9.8.3 and Generators classes KIzASRO5 and b84Y8s7p with javap -p -c. The transformer matches the subtraction or addition immediately before a write to electricityStored or a setEnergy call. It reads the actual stored amount either side of that write, so a capped generator earns only its accepted increase. For one step, energy, items, gas and infusion share an operation. A factory starts a fresh operation after each lane debit.

| Pinned tile class | Method | Write offsets |
| --- | --- | --- |
| ElectricMachine, DoubleElectricMachine, AdvancedElectricMachine | onUpdate | 66, 99, 159 |
| ChanceMachine, ChemicalOxidizer, ChemicalCrystallizer | onUpdate | 66, 84, 85 |
| MetallurgicInfuser, ChemicalWasher, ChemicalDissolutionChamber | onUpdate | 153, 102, 238 |
| DigitalMiner, Factory | onUpdate | 214, 439 and 508 |
| SolarGenerator, WindGenerator, GasGenerator, BioGenerator | onUpdate | 80, 94, 428, 325 |
| HeatGenerator | simulateHeat | 52 |

Class names omit the TileEntity prefix. The adapter tests check both instrumentation and idempotence on all 16 pinned classes. This covers 17 writes. Other machines, including reactor and turbine multiblocks, require independent checks before claiming coverage.

The pinned ForgeEnergyIntegration.toForge multiplies by GeneralConfig.TO_FORGE. MekanismUtils.clampToInt truncates positive fractions and caps at Integer.MAX_VALUE. The adapter follows this per-write conversion and does not carry fractional FE across events. It rejects nonpositive or nonfinite factors and observes blacklistForge. Stored joules remain a native measurement when the FE bridge is disabled.

## Reproduce

Use Java 8u514, Forge 14.23.5.2864, the [miner trial setup](../miner/README.md), a matching staged core and OFVYKsAk.jar in the disposable mods directory. Reserve loopback port 25775. The runner creates two separate disposable worlds, one after the other, without connected clients.

```bash
(cd forge-1.12.2 && bash gradlew --offline --no-daemon --max-workers=1 -PquestweftMaven="file://$CORE_MAVEN" build)
bash tools/forge-1.12.2/energy/run.sh
```

## Results

All 16 adapter tests passed. [Both server runs](trial.txt) used core 837e596c and adapter eca608ce. The infuser used 50 J per step. The generator accepted 12 J before filling, then zero while full and 350 J per ordinary step after a direct buffer reset. The gated task stayed at zero on the final infusion debit. Both worlds reached native joule readings of 19,950 and 69,300 on the final step.

| Server config | Consumed FE | Generated FE |
| --- | ---: | ---: |
| 0.25 FE per J, 4 J per FE, RF factor 0.4 | 2,400 | 17,229 |
| Same factors, Forge power blacklisted | 0 | 0 |

The initial fixture searched a sparse range of generator metadata and stopped on an invalid value before measuring energy. The corrected fixture uses bio-generator metadata 4 from BlockStateGenerator.GeneratorType.BIO_GENERATOR constructor offset 118. The two results above use the corrected fixture in fresh worlds.

These are direct server tests of the bio-generator and metallurgic infuser. Other listed sites have bytecode checks. The tests do not establish correct conversion for every generator type or for fractional accounting beyond the upstream integer conversion.
