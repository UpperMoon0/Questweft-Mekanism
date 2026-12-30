# Forge 1.12.2 dedicated acceptance

Use a disposable Forge 14.23.5.2864 server with Zulu 8u514, FTBLib 2985811, FTB Quests 3156637, FTB Utilities 3157548, Item Filters 3003364 and the [module dependencies](../../../forge-1.12.2/README.md). Use the matching MIT 0.0.1 Questweft build. The saved hashes identify the exact artifacts. Set a flat world with seed 1122, view distance 3, server IP 127.0.0.1 and online mode false. The launcher checks the loopback properties, copies an accepted EULA, and uses a separate fresh world and configuration in an ignored directory. It runs one test JVM with two active CPUs and a 512–1300 MiB heap.

Set JAVA_HOME to the JDK, SERVER_ROOT to the prepared server directory, CORE_REPO to the absolute local Maven repository path and CORE_JAR to its reobfuscated core JAR. Use absolute paths. Run from the adapter checkout.

```bash
export JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=2
(cd forge-1.12.2 && bash gradlew --no-daemon --max-workers=1 -PcoreRepo="file://$CORE_REPO" build)
bash tools/forge-1.12.2/run.sh
```

The [runner](../../../tools/forge-1.12.2/run.sh) compiles the test-only mod and remaps it against the build's own ForgeGradle classpath. The mod verifies the three task IDs imported from the [example chapter](../../../forge-1.12.2/examples/chapters), then installs independent test tasks with higher targets so that progress cannot saturate. Two server teams exercise attribution. No clients or paid accounts participate. The fixture places blocks directly and supplies input or energy. Client UI and survival placement are outside this check.

## One operation with two outputs

Use matching builds of the adapter and the batch-capable core. Earlier core builds lack ResourceEvents.producedBatch. This regression extends adapter commit 98a9168. The latest runner uses loopback port 25764. The [server trace](batch.txt) includes SHA-256 hashes of both candidate JARs, the pinned mods and the fixture.

The updated build passed 11 JVM tests. Run the fixture with GENERATORS=0 to reproduce the recorded server trial. The initial longer run stopped processing the second input because the dedicated world suspended tile ticks after 300 ticks with no players. The fixture now calls WorldServer.resetUpdateEntityTick and checks residency every tick. It does not shorten either recipe.

The Precision Sawmill trial checks both machine and item prerequisites. The machine quest requires one committed operation. The item quest requires three sticks. Each opens a different two-stage route to apple production. The fixture proves that both follow-up objectives start locked and become eligible after one brick. It checks already-open objectives separately, including a wildcard that counts all committed items. A second brick enters the saw only after all first-operation checks pass at tick 300.

| Commit | Machine operations | Open sticks | Open apples | Open wildcard | Apples after machine prerequisite | Apples after stick prerequisite | Physical sticks / apples |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Before first brick processes | 0 | 0 | 0 | 0 | 0 | 0 | 0 / 5 |
| First brick | 1 | 3 | 2 | 5 | 0 | 0 | 3 / 7 |
| Second brick | 2 | 6 | 4 | 10 | 2 | 2 | 6 / 9 |

The machine completion and the two item outputs share one operation object. The item batch credits all eligible results together after checking actual secondary slot growth. Basic, advanced, double and infuser recipes already share the same operation between processing and production. The crystallizer uses one token for gas consumption and its item result. The oxidizer emits only gas production. This test drives the native saw and oxidizer. Other recipe branches received source review.

## Original one-operation results at 98a9168

11 JVM tests passed. Mekanism 9.8.3.390 KIzASRO5 ran [without Generators](base.txt) and [with Generators](generators.txt) b84Y8s7p. To repeat the first trial use `GENERATORS=0 bash tools/forge-1.12.2/run.sh` with the optional JAR named OFVYKsAk.jar. The original run used port 25593. The [fixture](../../../tools/forge-1.12.2/Plant.java) checks the registered oxygen choice and calls the actual measurement probes. It never injects a formed structure.

* The 4×3×3 induction matrix has two ports, one cell and one provider. Both ports shared a structure. After setting 5,120 J through one port, the other reported 5,120 J. Capacity was 1,000,000,000 J or 400,000,000 FE at the default ratio. Removal of a corner casing made the readings unavailable. Replacing the casing restored the readings including 5,120 J.
* The fixture adds two test-only recipes through the native recipe API for deterministic quantities. A Precision Sawmill has a blocked byproduct slot for 30 ticks. The fixture then leaves five apples in that slot. The real machine processes one brick into three sticks and two apples with a guaranteed secondary roll. The physical slot reaches seven apples, while credited secondary units reach two. The operation count remains one. An early setup replaced the saw link when binding the oxidizer and correctly earned no saw credit. The final fixture appends the second link.
* A Chemical Oxidizer processes a clay ball into 125 mB oxygen. Gas stock and production both reach 125. Hydrogen production and all rival credits stay zero. No operating time is shortened.

The [upstream trace](../../UPSTREAM.md) and release classes `TileEntityChanceMachine.operate` and `ChanceOutput.applyOutputs` identify the two output slots. The hook checks the primary commit, then compares actual secondary growth and stack compatibility against the recipe. Gas selection uses `GasRegistry.getRegisteredGasses` and round-trips the exact name. The client search interaction was not exercised.

QIO, fission, SPS and modern waste processing are absent from this generation. Fusion and turbine operation, boiler and evaporation formation, transport and miner deliveries, ore-chain provenance, modified conversion ratios and independent misses on probabilistic recipes remain outside these trials. See the [compatibility table](../../COMPATIBILITY.md).

## Logistical transporters across a chunk boundary

The [installed run](transporter.txt) uses core 7920b3b and Mekanism 9.8.3 with Generators. Run the same Plant fixture above. Thirteen JVM tests passed, including the idempotent transformer check on the pinned class and a clock rollback test.

A chest at x=2061 supplies seven diamonds to a three-transporter line ending at x=2064. The target is full until tick 60. Neither the full target nor items en route increased the reading. The first physical diamond arrived at tick 143 and appeared in the completed-tick reading on the following tick. Seven physical insertions gave exactly 140 item-ticks. Both ends read the same network value. Removing the middle segment at tick 350 reduced the destination network to one node and replacing it at 390 restored three. These checks occurred after the transfer window expired.

In the KIzASRO5 binary, TransporterImpl.update calls InventoryUtils.putStackInInventory at bytecode offset 452 and TransitResponse.getRejected at 464. The hook wraps that single destination write and counts the response's getSendingAmount. It preserves the response. A missing hook makes the reading unavailable. The per-network weak keys retain no reference through the window values. The rolling window covers twenty completed world ticks. Reload starts a new window. Topology changes that retain the same network object may preserve its recent deliveries. Returns and circulation count as gross movement. The hook does not attest to a specific customer's order.

The earlier trial scope excluded transport. This run covers logistical items. Powered cable, fluid pipe, gas tube under load and miner delivery remain separate checks.

## Chemical filters and absent Generators

[Installed run](filters.txt) on core 169c856 with GENERATORS=0 checks four imported terms. Both chemical recipe filters and the crystallizer's item input were rejected with the specific field to clear. The oxidizer's clay ball input remained valid and earned 125 oxygen units. Invalid terms earned zero. The full 550-tick saw, matrix and transport suite passed again. The first attempt reached the old 100-second launcher cutoff during processing on the shared host. Only the fixture deadline was increased to 240 seconds.
