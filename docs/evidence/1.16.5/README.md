# Mekanism freight and reactor readings on Forge 1.16.5

## Play the chapter

Install Forge 36.2.42, Mekanism 10.1.2.457, Questweft 0.0.1 and this adapter 0.0.1 on both sides with FTB Quests 1605.3.7-build.199 and its [pinned dependencies](freight/mods.sha256). Use the core revision that provides `Processing.part`. Generators 10.1.2.457 is optional. The test adapter in the hash list contains a server fixture and must stay out of packs.

Back up your stopped server, then copy [Mekanism freight](chapters/0000000000763200.snbt) into `config/ftbquests/quests/chapters/` if its filename and IDs are free. Restart. Use the Quest Linker on the listed endpoints. Leave other endpoints for these items unlinked.

1. Mount a drive in a QIO drive array. Connect an importer and exporter to that frequency with adjacent inventories. Link both. Send 12 bread through the importer and let the exporter take them back out. The displayed gross throughput should reach 24. Repeated circulation counts again.
2. Run a line of logistical transporters between two inventories. Link the final transporter and send six iron ingots. Fill the receiver first to see progress stall. Then make space.
3. Power and link a Digital Miner. Set a filter and range for a diamond ore block. Turn Silk Touch off and leave free output slots. The last objective needs one actual diamond stored by the miner.

## Dedicated server observations

The [release build passed 18 tests](tests.txt) with the packaging from `d3de723`. The server probes used the adapter source at `4ca1f59` plus the changes here in separate temporary builds. The hooks are checked against actual upstream bytecode.

Each trial ran on loopback with no connected clients. The [fixture](../../../tools/forge-1.16.5/acceptance/TransferCheck.java) places blocks, supplies inventory and energy, and uses deterministic offline IDs for WeftA and WeftB in two separate FTB teams. The machine ticks and slot changes are native. These runs exercise server accounting independently of the player interface.

* [Without Generators](freight/events.txt), nine optional task types were absent. Both QIO endpoints resolved to one private frequency. The drive held 12 bread, the source beside the chunk boundary held six iron ingots and the miner held one diamond when the server saved with both receivers full. [First save](freight/checkpoint.snbt) and [final ledger](freight/owner.snbt) show the transition. A second JVM opened the same world. The QIO drive and pending stacks survived. Unblocking yielded 24 gross QIO movements and six accepted deliveries across x=15 to x=16. Both transporters were linked. All three imported objectives finished with zero rival credit.
* The Digital Miner started with 63 redstone in its first slot. One ore gave four dust split over two inventory slots. The first insertion completed a one-unit prerequisite. The parallel goal received four, its newly unlocked dependent received zero. The second ore gave five dust. The parallel total reached nine and the dependent received five. The test compares the actual drop counts because vanilla rolls vary. All inserts from a single mined block share one prerequisite snapshot, with distinct tokens for each retained quantity.
* [With Generators](generators/events.txt), the [structure fixture](../../../tools/forge-1.16.5/acceptance/GeneratorCheck.java) places complete fusion and fission reactors and an industrial turbine including blades. Mekanism validates the structures. The fixture directly supplies ignition energy, a filled hohlraum, coolant, fissile fuel and steam. The reactors ignite and exhaust their fuel. Five mB of fissile fuel yield five mB of nuclear waste. The turbine consumes steam and stores energy. Removing one casing from each structure invalidates all three readings. Replacing those blocks allows all three to form again. See [loaded artifacts](generators/mods.sha256).

The `Q16_MONITOR` rows compare nine linked FTB tasks with the upstream readings in this order. Fusion burning, fission fuel, waste, water, turbine steam, whole J/t, then the three formed flags for fusion, fission and the turbine. The fixture links two casings on one turbine. At tick 101 that yielded 9,980 mB and 28 J/t once. At tick 200 the broken structures gave zero across all nine. At tick 280 the reformed turbine gave 8,344 mB and 19 J/t. The rival received zero at every sample. See the [Generators trial ledger](generators/owner.snbt). This run also repeated the mining check with four dust from each ore.

## Replay

Use an empty, EULA-accepted Forge installation with libraries and the matching dependency filenames shown in the [manifest](freight/mods.sha256). Set JAVA8 to the Java 8 home. Run Gradle under a compatible build JDK. Use different new output directories.

~~~sh
fixture=tools/forge-1.16.5/acceptance/run.sh
unset GENERATORS
bash "$fixture" "$server" "$new_dir" "$core_jar" \
  -Porg.gradle.java.installations.paths="$JAVA8" -PquestweftMaven="$local_maven_url"
GENERATORS="$generators_jar" bash "$fixture" "$server" "$second_dir" "$core_jar" \
  -Porg.gradle.java.installations.paths="$JAVA8" -PquestweftMaven="$local_maven_url"
~~~

## Source and limits

These paths are relative to `mekanism/` in the [10.1.2.457 source jar](https://modmaven.dev/mekanism/Mekanism/1.16.5-10.1.2.457/Mekanism-1.16.5-10.1.2.457-sources.jar), SHA-256 `2a47af2cb7957fce959e459d50dfcebe11116b5afda221863e11c5b2ce3ebf9e`.

* `common/tile/qio/TileEntityQIOImporter.java` lines 73–91 simulate before extracting actual accepted units. `TileEntityQIOExporter.java` lines 219–236 insert into the receiver then remove by type from the frequency. Each successful extraction or removal is a separate transfer.
* `common/content/network/transmitter/LogisticalTransporterBase.java` line 177 calls the final inventory insertion. The hook ignores HOME returns and empty responses.
* `common/tile/machine/TileEntityDigitalMiner.java` line 456 commits a block's drops. Line 615 simulates space. Lines 641–648 insert the actual drops. Only retained amounts enter the production counter.
* `generators/common/content/turbine/TurbineMultiblockData.java` line 216 provides the displayed production rate. The objective reads whole native J/t. Stored energy and a displayed rate cannot prove the cumulative energy delivered to another machine.

Open checks include player-built structures and multiplayer interaction, sustained fuel and coolant supply, ore-to-waste and SPS provenance, unloaded transmitter boundaries and long-running conversion tests. No end-to-end attribution is claimed across independent transfer or processing stages. See the [measurement boundaries](../../UPSTREAM.md) for details.

## Chemical line, factory lanes and four additional structures

The [first run](lines/events.txt), [owner progress](lines/owner.snbt) and [loaded artifacts](lines/mods.sha256) used revision `d9aaed5` with the new disposable [line fixture](../../../tools/forge-1.16.5/acceptance/LineCheck.java). Use `Q16_LINES=1` with the same runner, a fresh directory and Generators unset. The fixture builds ordinary blocks in a new flat world. Upstream validators decide formation. No internal flag, recipe duration, progress or energy conversion constant is overridden.

| Tick | Server observation |
| --- | --- |
| 125 | With no power all operation counters were zero. The 3×4×3 induction matrix had one cell and one provider. The 3×6×3 boiler had one superheating element. The 4×4×4 evaporation plant reported height four. Each counted once across two links. The 7×7×7 SPS formed around a coil attached to the upper port. |
| 200 | With power, exactly one factory lane ran. The SPS processed the full 1,000 mB of externally supplied polonium and retained 1 mB of antimatter. |
| 430 | The first iron ore in the Basic Smelting Factory completed. An incompatible full output slot blocked the second. The Energized Smelter had also finished one ore. Oxidizing one lithium dust and crystallizing the resulting 100 mB of lithium yielded 100 mB produced, 100 mB consumed and one dust manufactured. |
| 650 | After clearing the obstruction at tick 430 the factory finished its second operation. The SPS counters remained at 1,000 and 1. The rival had zero credit. |

For a pack, link the oxidizer and crystallizer. Set the chemical output filter to `mekanism:lithium` in both processing objectives. An optional `mekanism:dust_lithium` input applies to oxidation. The fixture transfers the real gas stack between tanks with executed extraction and insertion. This does not test a pressurized tube or prove that all gas seen in a live plant came from one recipe. Use separate networks for provenance-sensitive orders. Link the SPS master identified by `sps_master` for cumulative polonium and antimatter. The fixture supplies fuel and charges the actual SPS port. Fuel manufacture, continuous plant cooling and energy generation remain separate checks.

Consult `common/content/sps/SPSValidator.java` lines 28–106 in the pinned source for the missing corners and coil orientation. `common/tile/multiblock/TileEntitySPSPort.java` lines 36–46 transfer energy to that coil. `common/config/GeneralConfig.java` lines 309–312 define defaults of 1,000 mB per antimatter unit and one million joules per mB of input. `common/content/sps/SPSMultiblockData.java` lines 87–111 and 145–161 settle actual input and output. See `data/mekanism/recipes/oxidizing/lithium.json` and `data/mekanism/recipes/crystallizing/lithium.json` in the release jar for the dust and gas quantities.

### Eligibility, filters and reformation

A [second run](line-recovery/events.txt) used the updated [core and adapter fixture](line-recovery/mods.sha256). See the [final owner ledger](line-recovery/owner.snbt) and [18 release module tests](line-recovery/tests.txt). It repeated the machine line and deliberately breached all four structures at tick 650. At tick 715 all four linked formed readings were zero. Replacing each missing block restored the four readings to one by tick 815. Polonium and antimatter counters stayed at 1,000 and 1 throughout the breach and repair.

Before supplying energy, the fixture tried provider calls that precisely matched unsupported old fields. It verified that all four chemical recipe filters and three unsupported input filters got zero credit. It then cleared these fields through the FTB task data reader. Oxidation retained a valid lithium dust input filter. Actual oxidation registered 100 mB of production and 100 mB of stored lithium before the transfer. The crystallizer then consumed 100 mB, made one dust and left zero in storage. The fixture also tested the registered selector rules for factory lanes, factory usage, miner activity and two matrix objectives. It rejected an empty string, malformed ID, water, the empty chemical and a missing ID as chemical stock filters. These were checks of server rules and persisted task data. No GUI clicks were used for these cases.

## Assisted chemical use and iron processing

Run with `Q16_ORE=1` using the [dedicated fixture](../../../tools/forge-1.16.5/acceptance/OreCheck.java). The first 45 ticks after loading inputs had no power and produced no chemical credit. The fixture then supplied machine energy and moved the actual output stacks to the next machine. One iron ore produced three clumps in the purification chamber, three dirty dust in the crusher, three dust in the enrichment chamber and three ingots in the energized smelter. The standalone operation count reached twelve including one infusion and one painting. A separate basic purifying factory completed one lane, then a second after the fixture cleared its blocked output. Neither lane advanced twice.

Use `questweft_mekanism:chemical_consumption` with the chemical in the output field. The linked standalone and factory tanks lost 546 mB of `mekanism:oxygen` in this run. The infuser spent 10 mB of `mekanism:carbon` to enrich an iron ingot and the painter spent 256 mB of `mekanism:red` on white wool. The fixture checked all three quantities against actual stock loss every tick. The second team received zero. See [server events](ore/events.txt), [owner save](ore/owner.snbt), [loaded jars](ore/mods.sha256) and [19 release tests](ore/tests.txt).

Chemical use measures spent material. It may advance before an item finishes and varies with the chemical usage multiplier. In the pinned source jar, `api/recipes/cache/CachedRecipe.java` lines 222 and 227 call `finishProcessing` and `useResources`. In `api/recipes/cache/chemical/ItemStackConstantChemicalToItemStackCachedRecipe.java` lines 120–153 the native code can debit gas at either call. `ItemStackChemicalToItemStackCachedRecipe.java` lines 84–91 debit on completion. Each lane samples its own call boundary even when the factory shares a tank. Final debits and the first item callback share an operation token. A preliminary test overfilled two tanks via direct setters, which caused the upstream implementation to clamp them. The adapter now ignores an initially over-capacity snapshot and the fixture fills only to native capacities.

## Removing and restoring Generators

The 1.16.5 adapter registers [the 28 reactor and turbine metrics](../../../forge-1.16.5/src/main/java/dev/nstut/questweft/mekanism/GeneratorMetrics.java) only with Mekanism Generators. FTB's chapter reader in this port already uses the core's `MissingStorage` and `StoredObjective` for missing types in the adapter namespace. This keeps the provider absent from the task picker. The updated core now names Mekanism Generators in the recovery title.

The [installed server test](../../../tools/forge-1.16.5/generators/run.py) used unmodified Questweft release jars and a separate, disposable [observer mod](../../../tools/forge-1.16.5/generators/GeneratorProbe.java). Its first boot assigned partial progress from 1 to 30 to a deterministic offline owner. No machines generated that progress. A second team stayed at zero. The first 28 tasks cover every generator type, with durations from 1,200 to 1,227 ticks. One intentionally stale nonempty filter checks preservation of old settings. The last two controls use a valid machine and item filter. The script requested a complete FTB rewrite by setting the file version to 12 before every boot. It verified migration to 13 and requested normal FTB and world saves.

| Installed mods | Loaded tasks | Evidence |
| --- | --- | --- |
| Mekanism and Generators | 30 live | [Log](generators-removal/present.txt) · [jars](generators-removal/present.sha256) |
| Only Generators removed | 28 inert and two live | [Log](generators-removal/absent.txt) · [jars](generators-removal/absent.sha256) |
| Same Generators jar restored | 30 live | [Log](generators-removal/restored.txt) · [jars](generators-removal/restored.sha256) |

The observer checked task identity, parent quest, maximum, team progress, class, login and tick behavior, and recovery title where applicable. The script compared the full normalized [first chapter](generators-removal/present-chapter.snbt) and [owner ledger](generators-removal/present-owner.snbt) against both subsequent saves. Preserve a full backup before removing a provider. Restore the same Generators release before reopening the original world to recover actual machines. Retaining quest definitions does not preserve Forge blocks or items after removal.

To reproduce, set `JAVA8` to a Java 8 JDK. From [the test directory](../../../tools/forge-1.16.5/generators/), run `bash probe.sh TEMPLATE NEW_PROBE_DIR`, then `python3 -B run.py TEMPLATE NEW_RUN CORE_JAR ADAPTER_JAR GENERATORS_JAR NEW_PROBE_DIR/q16generatortest.jar CORE_REPO`. Use a clean installed Forge 36.2.42 template with the pinned libraries, mods and accepted EULA, no world, and a sibling core source checkout for its flat-world and SNBT readers. Never install the observer in a playable instance.

The chapter and owner files were byte-identical across all three boots. Forge logged missing mappings for the removed Generators registries on the middle boot. The observer has no resource pack, so Forge also warned about its missing pack metadata. It loaded as a separate mod and reported the in-memory checks shown above.

## Returned freight, rerouting and reactor shutdown

Use the Generators profile in the [runner](../../../tools/forge-1.16.5/acceptance/run.sh). After the first iron ingot left the source barrel, the [fixture](../../../tools/forge-1.16.5/acceptance/TransferCheck.java) filled its destination. At tick 294 all six ingots were back at the source with zero throughput progress. It then opened another barrel. After the next extraction, it blocked that alternate and reopened the first receiver. The receiver and team counter reached four together at tick 400 and six at tick 440. The second team stayed at zero. The pair of logistical transporters straddled the x=16 chunk boundary. In `common/content/network/transmitter/LogisticalTransporterBase.java` lines 177–198, the final inventory insertion receives the `Path.HOME` flag before handling rejections and recalculating a route.

After reformation, the [generator fixture](../../../tools/forge-1.16.5/acceptance/GeneratorCheck.java) supplied 160 mB of fissile fuel, 200,000 mB of water and a one mB/t rate limit. The water became 200,000 mB of heated coolant. At ticks 360 and 400 the paused reactor had 80 mB fuel and 85 mB waste, including the original five. After restart it exhausted the remaining fuel and reached 165 mB waste. The test compared the fuel and waste balance every tick and checked all ten live readings at the sampled ticks. See `generators/common/content/fission/FissionReactorMultiblockData.java` lines 167–176 and 340–373 in the source jar. This checks a finite charge and coolant depletion. It does not prove continuous fuel or water supply.

See [events](return-cooling/events.txt), [owner ledger](return-cooling/owner.snbt) and [loaded jars](return-cooling/mods.sha256). The fixture build predates the guard against overfilled assisted-machine tanks. These tests use the unchanged reactor, transporter, QIO and miner paths. The disposable server used a flat world seeded by the core's `tools/forge-1.16.5/flat.py` with seed 1048576.

## Loaded transmitter networks

Run the acceptance script with `Q16_NETWORKS=1`. [NetworkCheck](../../../tools/forge-1.16.5/acceptance/NetworkCheck.java) links the two end transmitters at x=15 and x=17 in adjacent loaded chunks for each of a universal cable, mechanical pipe and pressurized tube. Shared network identity yielded three nodes per line. Simulated insertion left all stocks zero. Executing the same calls yielded 100 J, 100 mB water and 100 mB oxygen. Adding east receivers emptied each network and delivered all 100 units into the respective energy cube and tanks. The measured pipe and tube rates each reached 100 for the transfer tick and returned to zero. Removing each center segment split the identities and gave two total linked nodes per line. Restoring each segment gave three again. The rival stayed at zero. See [ticks](networks/events.txt), [final ledger](networks/owner.snbt) and [installed jars](networks/mods.sha256).

In the pinned source jar, `common/tile/transmitter/TileEntityTransmitter.java` lines 378–387 gate sided insertion on NORMAL or PULL. The fixture connects west containers and inserts directly through the PULL face. It checks delivery into real receivers, without testing extraction from a filled source. Under `common/content/network/`, `FluidNetwork.java` lines 175–195 and `BoxedChemicalNetwork.java` lines 278–299 expose the last tick's emitted amount. These are transient samples. A polling interval can miss brief transfers. Both chunks stayed loaded throughout.

## Ore, reactor waste and SPS provenance

For a uranium route, the installed 10.1.2.457 jar has the following recipes under `data/mekanism/recipes/processing/uranium/`. These file names also give the path after `mekanism:processing/uranium/` if the `.json` suffix is removed.

1. `dust/from_ore.json` yields two dust per ore. `ingot/from_dust_smelting.json` yields one ingot per dust. `yellow_cake_uranium.json` yields two yellow cake per ingot.
2. `uranium_oxide.json` oxidizes one yellow cake to 250 mB of oxide. Despite its name, `sulfuric_acid.json` combines 1 mB each of hydrofluoric acid and uranium oxide into 2 mB of uranium hexafluoride. `fissile_fuel.json` centrifuges that gas to fuel at 1:1.
3. In the pinned source, `generators/common/content/fission/FissionReactorMultiblockData.java` lines 373–399 take fuel from the pooled tank, carry fractional burn and waste, and insert whole units of nuclear waste. Overflow can radiate. Retained waste alone cannot establish total burn.
4. `mekanism:processing/lategame/polonium` activates 10 mB of nuclear waste to 1 mB of polonium. `common/content/sps/SPSMultiblockData.java` lines 145–161 debit the input tank and carry the remainder toward the configured antimatter ratio.

`api/chemical/ChemicalStack.java` lines 23–30 and 54–77 store the chemical and amount and compare types. Once two sources feed the same tank there is no per-unit origin to recover from those stacks. Use separate linked objectives for each stage. For a controlled balance test, empty all intermediate buffers and isolate the supply and outlets before starting. The iron ore, charged reactor and supplied SPS runs above validate individual stages. A continuous uranium ore to antimatter line remains untested.

## Forge Energy configuration

[ConversionCheck](../../../tools/forge-1.16.5/acceptance/ConversionCheck.java) links one basic energy cube to an `energy_stored` task and compares the native tank, Forge capability and two FTB teams. Use the replay command above without Generators in a new output directory for each setting. Set `Q16_FLAT` to the absolute path of the core checkout's `tools/forge-1.16.5/flat.py` for the same preseeded flat world used for these two boots. The earlier network run used the server's flat preset and logged `Not a registry ops` during world creation. Its checks relied only on placed blocks at y=120.

With `Q16_ENERGY=changed`, 100 J was visible as 25 FE. Simulating insertion of 8 FE left native storage and owner progress at 100. Executing it increased both to 132 J and the displayed Forge reading to 33 FE. Rival progress stayed zero. See [configuration](changed/energy.toml), [events](changed/events.txt), [owner](changed/owner.snbt) and [jar hashes](changed/mods.sha256).

With `Q16_ENERGY=disabled` the same cube exposed no Forge Energy capability on its west face. Native insertion still worked. Owner progress and storage were 100 J at both observations, with zero rival progress. See [configuration](disabled/energy.toml), [events](disabled/events.txt), [owner](disabled/owner.snbt) and [jar hashes](disabled/mods.sha256).

These network and conversion tests used the production source at `24a64bf` with disposable observers compiled into each fixture jar. They used deterministic offline FTB identities and no logged-in clients. The two settings were tested on separate world starts, without a live config reload or long-running conversion soak.

In the pinned Mekanism source, `common/config/GeneralConfig.java` lines 199–205 define `blacklistForge` as a world restart option and set the defaults to 2.5 J/FE and 0.4 FE/J. Under `common/integration/energy/forgeenergy/`, `ForgeEnergyCompat.java` lines 27–28 gate access and `ForgeEnergyIntegration.java` lines 18–48 convert requests and displayed storage. [LegacyMetrics.energy](../../../forge-1.16.5/src/main/java/dev/nstut/questweft/mekanism/LegacyMetrics.java) sums native storage and reports whole joules. Configure the two reciprocal multipliers in `config/Mekanism/general.toml` before starting the world. Keep the quest threshold in joules.
