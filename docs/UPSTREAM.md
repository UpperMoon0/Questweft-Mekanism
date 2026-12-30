# Mekanism integration source review

These are upstream candidates only. FTB dependencies, game startup and machine acceptance remain separate checks.

| Minecraft | Loader | Mekanism | Modrinth release | Optional Generators release |
|---|---|---|---|---|
| 1.12.2 | Forge | 9.8.3.390 | KIzASRO5 | b84Y8s7p |
| 1.16.5 | Forge | 10.1.2.457 | DlhxRTKL | mUCrqgw0 |
| 1.20.1 | Forge | 10.4.16.80 | uxe1WQp4 | Th4Czz4N |
| 1.21.1 | NeoForge | 10.7.20.86 | FySlQ9qE | iOQs2QhH |
| 26.1.2 | NeoForge | development only | — | — |

Checked [Mekanism](https://api.modrinth.com/v2/project/Ce6I4WUE/version), [Generators](https://api.modrinth.com/v2/project/OFVYKsAk/version), [ModMaven](https://modmaven.dev/mekanism/Mekanism/maven-metadata.xml) and [upstream refs](https://github.com/mekanism/Mekanism). No matching stable build for 26.1.2 in those catalogs. Modrinth NeoForge searches yielded add-ons only. 26.4.1 is a different target. The 26.1 branch (4718860a0c98598cf1b34e9f631b24eaa7c7ff47) introduces transaction commit in src/api/java/mekanism/api/recipes/cache/CachedRecipe.java around line 285. Observing finishProcessing before commit would award rolled-back operations.

For 1.16.5 through 1.21.1, ModMaven serves the main jar and generators classifier for `mekanism:Mekanism:<minecraft>-<version>`. Inspected corresponding sources jars including API and generators classes. SHA-256 in ascending game version order

```
2a47af2cb7957fce959e459d50dfcebe11116b5afda221863e11c5b2ce3ebf9e
6e86d0f84a15fb0b2e95c9b5bdd8a464b3ea2140cc907ef177ca9b20b1b282a7
a5b058ec1cd3cf2a6d1461e1f483b6bbb673918c20c004e6aac73fbdf8581dca
```

For 1.12.2 use Modrinth Maven `maven.modrinth:Ce6I4WUE:KIzASRO5` or the [release jar](https://cdn.modrinth.com/data/Ce6I4WUE/versions/9.8.3/Mekanism-1.12.2-9.8.3.390.jar) whose SHA-512 matched Modrinth. ModMaven sources returned 404. Reviewed [9.8.3 version bump](https://github.com/mekanism/Mekanism/tree/81ef5fb990829c39e54b31e0463f4c15b1b57c1d/src/main/java/mekanism) on the official 1.12 branch. Factory class timestamp 2019-12-01 07:55 follows that commit by two minutes. The release binary was also checked with javap and invokes operate(II)V at bytecode offset 474. No exact 390 tag found, so the build tests dispatch against the release binary itself. Current branch head includes later miner and factory changes.

## Measurement boundaries

Paths below are relative to mekanism/ in each source jar, or src/main/java/mekanism/ on 1.12.

* **Completion** — 1.12 common/tile/TileEntityFactory.java:281–296 runs operate per process, clears progress and consumes energy. Its NBT progress is resumable. Verify the successful recipe dispatch in operate at 655 onward. A progress reset alone can also happen when inputs disappear. In v10 common/tile/factory/TileEntityFactory creates a recipe monitor per process. api/recipes/cache/CachedRecipe.java:222,321,347 respectively calls finishProcessing(operations) then onFinish. The callback runs once per batch. In 1.16 ItemStackToItemStackCachedRecipe and later OneInputCachedRecipe, invalid cached inputs can skip the actual output. Capture recipe identity, machine and lane, confirm output handler execution and distinguish operations from produced amounts. Deduplicate lane events by execution sequence, including multiple completions within a tick. Never award both the outer callback and the inner output. Energy is spent on intermediate ticks as well.
* **Chemicals** — 1.12 api/gas/GasStack.amount is int. v10 api/chemical/ChemicalStack.getAmount is long. Keep gas, infusion, pigment and slurry namespaces distinct before 1.21.1, where chemicals are unified. common/content/sps/SPSMultiblockData.java:155,156,189 inserts whole antimatter units only after enough input. Count executed insertion less remainder, excluding simulations. lastProcessed describes input. Never infer nuclear processing from waste entering a tank. Use a verified processing recipe and its actual input and output.
* **Energy** — common/tile/prefab/TileEntityElectricBlock.getEnergy is double on 1.12. v10 api/energy/IEnergyContainer uses FloatingLong through 1.20.1 and long in 1.21.1. Preserve native joules, fractions and overflow checks. Use RFIntegration on 1.12, common/config/GeneralConfig.TO_FORGE on 1.16 and api/energy/IEnergyConversionHelper.INSTANCE.feConversion() thereafter. Ratios are configurable. In common/content/matrix/SynchronizedMatrixData (legacy), getEnergyPostQueue accounts for queued transfers. MatrixMultiblockData in v10 exposes getStorageCap, getEnergy, getLastInput and getLastOutput separately. Cable movement via common/content/network/EnergyNetwork is transfer only. Re-resolve after adoptTransmittersAndAcceptorsFrom. Never count cached contents once per cable.
* **Infrastructure** — check common/lib/multiblock/MultiblockData.isFormed and non-null inventoryID on v10, deduplicate all ports, and invalidate on disassembly. common/content/boiler/BoilerMultiblockData.lastBoilRate measures boiling. common/content/evaporation/EvaporationMultiblockData.lastGain assumes unit output and cannot certify exact production. Under generators/common/content, fission/FissionReactorMultiblockData.lastBurnRate tracks fuel burned, fusion/FusionReactorMultiblockData.isBurning tracks activity and turbine/TurbineMultiblockData inserts generated energy internally at lines 127,140,154. lastSteamInput measures intake. Isolate all these classes behind Generators presence. Legacy generators/common/FusionReactor.isBurning exists but legacy lacks fission, SPS and QIO.
* **Access and lifecycle** — use common/tile/component/TileComponentSecurity.getOwnerUUID on supported secured tiles, with server access checks and explicit authorized binding where ownership is absent. Recheck on replacement, ownership changes and reload. TileComponentUpgrade.getUpgrades returns installed count. In v10 common/content/qio/QIOFrequency.getTotalItemCount is aggregate stock. getStored takes HashedItem in 1.16, either HashedItem or ItemStack in 1.20 and ItemStack in 1.21.1. Deduplicate by frequency identity including security scope and invalidate on deactivation. Never trust client mirrors. common/tile/machine/TileEntityDigitalMiner.tryMineBlock may fail. Verify successful replacement/removal and drop handling. Legacy common/tile/TileEntityDigitalMiner.java:240 checks canInsert and setReplace before adding drops. Ejection is separate logistics.

## Standalone and factory recipe verification

- 9.8.3.390 dispatches `BasicMachineRecipe.operate(NonNullList,int,int)` once inside each of `TileEntityFactory.operate` and `TileEntityElectricMachine.operate`. The hook preserves the call and checks the actual consumption against `ItemStackInput.ingredient` and the actual insertion against `ItemStackOutput.output`. The two lane work branches in `TileEntityFactory.onUpdate` update electricityStored at bytecode offsets 439 and 508. The binary test checks the hook sites, reset and increments and a duplicate transformation. The newer API's registry ID has no equivalent here.
- 10.1.2.457 creates `ItemStackToItemStackCachedRecipe` in `TileEntityElectricMachine` and `TileEntityItemStackToItemStackFactory`. Decorate its constructor arguments, retaining the exact slot pair from the standalone tile or `ProcessInfo`. QIO removal clears drives without toggling validity, so verify that the owning frequency manager still holds that exact frequency.
- 10.4.16.80 and 10.7.20.86 use `OneInputCachedRecipe.itemToItem` in the corresponding two classes. The standalone subclasses are Crusher, Energized Smelter and Enrichment Chamber. Match the holder through the current recipe list. Each cache wraps its own input and output handlers and emits only after both slot deltas match the batch.

## Chemical-assisted machine commits and structure readings

- In 9.8.3.390, inspect `TileEntityAdvancedElectricMachine` and `TileEntityFactory` dispatch to `AdvancedMachineRecipe.operate`, plus `TileEntityMetallurgicInfuser` dispatch to `MetallurgicInfuserRecipe.output`. Check both item slot deltas at that dispatch. Gas can already have been consumed on earlier ticks.
- In 10.1.2.457, 10.4.16.80 and 10.7.20.86, bind the machine or lane slots at `createNewCachedRecipe` return. Pair the argument to `CachedRecipe.process`'s `finishProcessing(int)` call with the slot changes immediately after the call. Recipe cache creation, chemical drain and stalled ticks give no credit. Check the individual infusion and painting implementations before using the unified chemical types introduced in 10.7.
- On 9.8, the last two integer arguments of `DoubleMachineRecipe.operate` are secondary input and output. On `ChanceMachineRecipe.operate` they are primary output and byproduct. The factory uses slot 4 for both secondary roles. On all three Mekanism 10 builds inspect `TileEntityCombiner`, `TileEntityPrecisionSawmill`, `TileEntityCombiningFactory` and `TileEntitySawingFactory`. Combining lanes share `extraSlot`. Sawing lanes have separate primary outputs. The 10.7 fixtures use the shipped recipes `combining/packed_mud` and `sawing/log/oak`.
- Compare 9.8 `SynchronizedBoilerData.waterStored` and `steamStored` with Mekanism 10 boiler water and steam tanks. The turbine data field `lastSteamInput` measures accepted steam. Flow through the rotors has a separate reading. Use live formed structure identity to collapse multiple ports.

## Shared scopes on 1.21.1

- `common/lib/frequency/TileComponentFrequency.setFrequencyFromData` obtains a selected frequency through the relevant owner and security manager. `common/content/qio/IQIOFrequencyHolder.getQIOFrequency` retrieves that selected object. Each task resolves the current valid frequency, ignoring removed frequencies. Private frequencies may have identical display names.
- `common/lib/multiblock/IMultiblock.getMultiblock` returns default data for an unformed structure. Check formation and the inventory UUID before accepting a reading. `MultiblockData.onCreated` associates internal components with the live structure and `remove` clears those associations. Use that structure for both the energy reading and the identity of a linked induction cell.
- `common/util/MekanismUtils.getLastKnownUsername` consults the NeoForge username cache before the Minecraft server profile cache. GameTestServer lacks the latter. The isolated acceptance run seeds the former with two fictional private frequency owners. Its QIO endpoints and frequency managers are real Mekanism instances.

## Shared storage and transport

In 9.8.3.390 `TileEntityQuantumEntangloporter.getEnergy` and `getTankInfo` read frequency fields, while `TileEntityUniversalCable.getEnergy` and `TileEntityPressurizedTube.getTankInfo` can return whole network buffers. The legacy local-stock probes exclude those endpoints. The regression exercises the pinned classes and checks that an energy cube remains eligible.

In 10.1, 10.4 and 10.7, the entangloporter delegates to `InventoryFrequency`. Use the port to read the contents, and the live frequency as the shared identity. Version 10.1 needs an additional exact manager lookup because `hasFrequency()` only checks validity. The later methods also check removal. The v10 cable and tube inherit from `TileEntityTransmitter`, outside the eligible machine hierarchy.

## Matrix hardware, evaporation and optional legacy Generators

- In 9.8.3.390, use the formed induction structure's hardware and transfer data. Apply the server's `general.TO_FORGE.val()` ratio only when Forge Energy is enabled. `ForgeEnergyIntegration.toForge` narrows to an integer, so retain double precision and floor at the whole-unit reporting boundary for large capacities.
- The legacy Generators artifact is `maven.modrinth:OFVYKsAk:b84Y8s7p` (9.8.3.390). `TileEntityTurbineCasing.onUpdate` updates `clientFlow` on the server when generating and resets it when idle. `TileEntityReactorBlock.fusionReactor` points to the shared reactor. Require both formation and `FusionReactor.isBurning` for active fusion. Exclude the associated shared buffers from local stock probes.
- On 10.1.2.457, 10.4.16.80 and 10.7.20.86, `MatrixMultiblockData` exposes installed cell and provider counts and the hardware transfer cap. This cap differs from the most recent input or output. For evaporation read the output tank and height of the formed plant. For QIO use the server's drive collection and item type counters, sharing one measurement per frequency.

## Reaction and thermal readings

- In 10.1.2.457, 10.4.16.80 and 10.7.20.86, `SPSMultiblockData.tick` advances fractional progress. `process(long)` returns the amount actually removed by `inputTank.shrinkStack`, credits the internal batch counter and attempts output insertion only at whole-batch boundaries. The probe observes the change to the output tank strictly inside this method. In 10.7.20.86, `ChemicalUtil.emit` can drain this tank later in the same tick. Sampling the tank at tick end loses real production. Each structure has a ring of 21 input/output pairs (20 completed ticks and the open tick), reset on discontinuity.
- `FissionReactorMultiblockData.burnFuel` sets `lastBurnRate` after limiting by fuel, fuel assemblies and configured rate. Inactive ticks clear it. Use 1,000 µB per mB and truncate remaining fractions. `fuelTank` and `wasteTank` report physical stock, excluding fractional bookkeeping and any waste released to the environment. `getDamagePercent` rounds.
- In 9.8.3.390 the fusion reactor exposes the previous completed thermal update through `getPlasmaTemp` and `getCaseTemp`. Its D-T tank belongs to the controller. In 10.x, `FusionReactorMultiblockData` exposes temperatures and a shared fuel tank. A hot casing alone does not imply ongoing fusion.
- Checked the iron example against the 10.7.20.86 artifact under `data/mekanism/recipe/processing/iron`, specifically `dirty_dust/from_clump`, `dust/from_dirty_dust` and `ingot/from_dust_smelting`.

## Cumulative chemical orders and item yields

In 9.8.3.390, `TileEntityChemicalOxidizer.operate` delegates to `OxidationRecipe.operate`, which consumes inventory slot 0 and writes the gas tank. `TileEntityChemicalCrystallizer.operate` delegates to `CrystallizerRecipe.operate`, which consumes the gas tank and inserts into slot 1. The Forge plugin wraps only these exact descriptors and preserves the original call. The binary regression transforms both pinned classes twice and verifies one hook per class.

In 10.1.2.457, 10.4.16.80 and 10.7.20.86, these machines drain or fill their containers before calling `RecipeCacheLookupMonitor.updateAndProcess()` once. The observation interval starts after inventory and tank transfer, immediately before that call, and ends at method return. Require both chemical and item changes of the correct sign. Snapshot the chemical identity before a crystallizer empties its tank. The two earlier versions choose the active tank from `MergedChemicalTank`. The newer version has a unified registry. Universal production credits the newly inserted item count, separately from any operation count.

For the SPS, `TileEntityMultiblock.onUpdateServer` delegates to `MultiblockData.tick` only at the master endpoint. `TileEntitySPSPort` extends `TileEntitySPSCasing`. Publish the current tick's reaction totals from the formed master alone using the live SPS window object as the same-tick token. The SPS-specific task IDs isolate antimatter production from reversible item oxidation recipes. The same window also supports the independent rolling probes.

## Transport references

For 9.8.3.390 inspect `api/transmitters/DynamicNetwork`, `common/transmitters/grid` and `common/tile/TileEntityQuantumEntangloporter`. For 10.1.2.457, 10.4.16.80 and 10.7.20.86 inspect `common/lib/transmitter/DynamicNetwork` and `common/content/network`. The first two Mekanism 10 builds expose BoxedChemicalNetwork and FloatingLong energy. The last uses ChemicalNetwork and long energy. Each sampled pipe or tube transfer comes from the previous accepted distribution pass. Capacity uses the same representation as the underlying tank. Mekanism 9's getPower() scales the earlier buffer, so it cannot establish accepted energy transfer. Cable tasks expose size, buffer and capacity only.

The probe requires a valid transmitter and membership in its current network. For 10.7 use the position lookup and compare transmitter identity. Earlier versions use upstream membership sets. Sample on the server and never retain the dynamic network.

## Structure tests

For 9.8.3.390 the placement metadata comes from `BlockStateBasic.BasicBlockType` and `BlockStateMachine.MachineType`. Inspect `SynchronizedMatrixData` for the queue, simulation and storage limits. Inspect `TileEntityFactory.onUpdate` for per-lane progress, energy and output slots. `TileEntityBoilerCasing` runs the boil cycle against `SynchronizedBoilerData`.

For Mekanism 10, check the structure validators alongside the matching version of `SPSMultiblockData`, `MatrixMultiblockData`, `BoilerMultiblockData` and `EvaporationMultiblockData`. The tests use the coil-facing SPS port as an energy input and let the elected master run the reaction. For Generators, the fusion test uses a filled hohlraum and the reactor energy-input method. The fission test follows the rate limit, coolant and waste tanks. The turbine test installs rotor blades and supplies steam. Mekanism 10.4 uses gas handlers and FloatingLong energy values while 10.7 uses chemical handlers and long joule counts.

### Forge 1.16.5 details

In Mekanism 10.1.2.457, `TileEntityInductionCell` extends `TileEntityMekanism` and keeps its own internal energy container. It does not expose a parent multiblock. `LegacyMetrics.storage` excludes the cell so it cannot add a second reading to the matrix total. Two formed ports instead resolve to one live `MatrixMultiblockData`. Test both ports before and after physically restoring a missing casing.

`TileEntityMultiblock.onNeighborChange` (lines 390–405) documents limits on detecting interior changes. In the integrated-server fixture, removing only the central pressure disperser left the boiler formed 45 ticks later. Questweft follows the formed state reported by Mekanism. The teardown fixture therefore breaches the outer casing and requires both an unformed upstream structure and no measurement identity.
