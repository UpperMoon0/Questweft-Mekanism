# Forge 1.12.2 dedicated acceptance

Use a disposable Forge 14.23.5.2864 server with Zulu 8u514, FTBLib 2985811, FTB Quests 3156637, FTB Utilities 3157548, Item Filters 3003364 and the [module dependencies](../../../forge-1.12.2/README.md). Use the matching MIT 0.0.1 Questweft build. The saved hashes identify the exact artifacts. Set a flat world with seed 1122, view distance 3, server IP 127.0.0.1 and online mode false. The launcher checks the loopback properties, copies an accepted EULA, and uses a separate fresh world and configuration in an ignored directory. It runs one test JVM with two active CPUs and a 512–1300 MiB heap.

Set JAVA_HOME to the JDK, SERVER_ROOT to the prepared server directory, CORE_REPO to the absolute local Maven repository path and CORE_JAR to its reobfuscated core JAR. Use absolute paths. Run from the adapter checkout.

```bash
export JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=2
(cd forge-1.12.2 && bash gradlew --no-daemon --max-workers=1 -PcoreRepo="file://$CORE_REPO" build)
bash tools/forge-1.12.2/run.sh
```

The [runner](../../../tools/forge-1.12.2/run.sh) compiles the test-only mod and remaps it against the build's own ForgeGradle classpath. The mod verifies the three task IDs imported from the [example chapter](../../../forge-1.12.2/examples/chapters), then installs independent test tasks with higher targets so that progress cannot saturate. Two server teams exercise attribution. No clients or paid accounts participate. The fixture places blocks directly and supplies input or energy. Client UI and survival placement are outside this check.

## Results on 4ca1f59 plus this change

11 JVM tests passed. Mekanism 9.8.3.390 KIzASRO5 ran [without Generators](base.txt) and [with Generators](generators.txt) b84Y8s7p. To repeat the first trial use `GENERATORS=0 bash tools/forge-1.12.2/run.sh` with the optional JAR named OFVYKsAk.jar. Port 25593 is used. The [fixture](../../../tools/forge-1.12.2/Plant.java) checks the registered oxygen choice and calls the actual measurement probes. It never injects a formed structure.

* The 4×3×3 induction matrix has two ports, one cell and one provider. Both ports shared a structure. After setting 5,120 J through one port, the other reported 5,120 J. Capacity was 1,000,000,000 J or 400,000,000 FE at the default ratio. Removal of a corner casing made the readings unavailable. Replacing the casing restored the readings including 5,120 J.
* The fixture adds two test-only recipes through the native recipe API for deterministic quantities. A Precision Sawmill has a blocked byproduct slot for 30 ticks. The fixture then leaves five apples in that slot. The real machine processes one brick into three sticks and two apples with a guaranteed secondary roll. The physical slot reaches seven apples, while credited secondary units reach two. The operation count remains one. An early setup replaced the saw link when binding the oxidizer and correctly earned no saw credit. The final fixture appends the second link.
* A Chemical Oxidizer processes a clay ball into 125 mB oxygen. Gas stock and production both reach 125. Hydrogen production and all rival credits stay zero. No operating time is shortened.

The [upstream trace](../../UPSTREAM.md) and release classes `TileEntityChanceMachine.operate` and `ChanceOutput.applyOutputs` identify the two output slots. The hook checks the primary commit, then compares actual secondary growth and stack compatibility against the recipe. Gas selection uses `GasRegistry.getRegisteredGasses` and round-trips the exact name. The client search interaction was not exercised.

QIO, fission, SPS and modern waste processing are absent from this generation. Fusion and turbine operation, boiler and evaporation formation, transport and miner deliveries, ore-chain provenance, modified conversion ratios and independent misses on probabilistic recipes remain outside these trials. See the [compatibility table](../../COMPATIBILITY.md).
