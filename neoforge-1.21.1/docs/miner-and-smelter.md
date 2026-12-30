# Mining and machine debits on NeoForge 1.21.1

Use the [task fragments](../examples/miner-and-smelter.snbt) with unused IDs and parallel tasks. Link the Digital Miner and Energized Smelter to the same team. Restrict the miner to gold blocks and put two within its search range. Smelt one raw iron without upgrades. With the tested server defaults this produced two mined items, 4,000 FE of smelter work and one smelting operation. Other linked machines can also contribute to the FE task.

## What earns progress

* `miner_output` counts drops inserted directly into the miner during mining. A scan, a blocked inventory, a slot refill and later overflow retries earn zero. A mined block can produce several items. Drops routed to overflow are excluded.
* `questweft:energy_consumption` observes the positive joule delta during the default cached recipe debit on machine energy containers. It uses Mekanism's enabled FE conversion, rounded by Mekanism on each debit. With FE conversion disabled it records no FE. Slot refills, external drains, generator output and the miner motor are outside this hook. Stored energy and native usage measurements remain in joules and J/t.
* The first operation on a factory lane shares its final debit token with its outputs. The same applies to standalone smelting, oxidation and crystallization. A second lane can earn credit for a task unlocked by the first, even during the same tick.
* The chemical stock selector lists nonempty registry entries by ID and name. Oxidizer production and crystallizer consumption accept chemical output filters in mB. Only the oxidizer supports an item input. SPS totals use the reaction master and allow only polonium consumed or antimatter produced respectively. A registered chemical does not guarantee a machine recipe.
* When Generators is absent, 19 named tasks retain their original data through the inert core fallback. Unknown IDs in the installed namespace remain errors. The fixture checks each task's type, count and scope on a read/write cycle and native registration when present. It does not restart a modpack or click through the GUI.

See the [pinned sources](https://modmaven.dev/mekanism/Mekanism/1.21.1-10.7.20.86/Mekanism-1.21.1-10.7.20.86-sources.jar) for TileEntityDigitalMiner.add and CachedRecipe.process. The [server fixture](../src/acceptance/java/dev/nstut/questweft/mekanism/MekanismGameTest.java) starts the miner without power, fills its slots, restores capacity and compares both team ledgers against the drops. The smelter has a sequential debit then operation alongside an independent operation. Two parallel factory lanes stop and resume after an external drain. These are machine and FTB tests with programmatically arranged links. Chunk crossings, restart during mining, alternative conversion settings and nuclear fuel provenance remain unverified here.

## Verification

Revision 9455d2e, adapter and core 0.0.1. Use the [QIO build commands and versions](qio-route.md#verified-build) with a local Maven core containing Processing.registerChemical and UnavailableTask.optional. With Java 21, Minecraft 1.21.1, NeoForge 21.1.240, Mekanism 10.7.20.86 and matching optional Generators, 21 JVM tests passed. Dedicated GameTests passed first without Generators and then with it. Selected console lines and SHA-256 digests follow.

```text
CHEMICAL_CHOICES count=64 hydrogen=1 oxygen=1 empty=0 item=0
GENERATOR_TASKS loaded=false checked=19
QIO_ROUTE blocked=0 partial=3 imported=9 exported=9 delivered=6 destination=6 team=9/9/6 wrong=0 rival=0
SMELTER_UNLOCK finalFE=4000 dependent=0 open=1
FACTORY_ENERGY joules=20000 laneJ=50 feEnabled=true ratio=2.5 creditedFE=8000 rival=0
FACTORY_UNLOCK first=1 open=2 dependent=1
DIGITAL_MINER scan=2 unpowered=0 full=0 mined=2 team=2 wrong=0 rival=0
[19:41:48] [Server thread/INFO] [minecraft/GameTestServer]: All 16 required tests passed :)
CHEMICAL_CHOICES count=67 hydrogen=1 oxygen=1 empty=0 item=0
GENERATOR_TASKS loaded=true checked=19
QIO_ROUTE blocked=0 partial=3 imported=9 exported=9 delivered=6 destination=6 team=9/9/6 wrong=0 rival=0
SMELTER_UNLOCK finalFE=4000 dependent=0 open=1
FACTORY_ENERGY joules=20000 laneJ=50 feEnabled=true ratio=2.5 creditedFE=8000 rival=0
FACTORY_UNLOCK first=1 open=2 dependent=1
DIGITAL_MINER scan=2 unpowered=0 full=0 mined=2 team=2 wrong=0 rival=0
[19:42:31] [Server thread/INFO] [minecraft/GameTestServer]: All 19 required tests passed :)
2d70536c20b4506b9ccbb894df70ddeb210e8470095feb934fd9b0b975100a52  questweft_mekanism-neoforge-1.21.1-0.0.1.jar
74593ad858af75ff17fb29929b22ca03bbed75d73c92368976c12fefef151e06  questweft-neoforge-1.21.1-0.0.1.jar
```

## Multiple drops from a single block

Revision c47f702 requires Questweft core with Processing.recordBatch. All accepted drops from one call to TileEntityDigitalMiner.add share a single task update. To reproduce, run the same commands above with the new core. After the gold test, reset the miner, give it empty slots, refresh its energy every 25 ticks and use a minecraft:flower_pots filter on two potted dandelions. Both vanilla blocks drop a flower and a pot. The first block completes a one-item prerequisite. Only the second block contributes to its dependent task. A parallel task counts all four items and a filtered task counts the two dandelions. A rival team receives zero.

The first trial supplied intermittent power and limited free slots. Only one pot and one flower were present at the checkpoint. The final fixture supplies sustained power and ample space to exercise both blocks. The following results cover 21 passing JVM tests and the dedicated server profiles with Generators absent then present. The [separate three-boot test](../../tools/generators-1.21.1/README.md) checks installed removal and restoration on the earlier adapter.

```text
GENERATOR_TASKS loaded=false checked=19
DIGITAL_MINER scan=2 unpowered=0 full=0 mined=2 team=2 wrong=0 rival=0
MINER_BATCH flowers=2 pots=2 open=4 dependent=2 filtered=2 pending=0
[04:03:25] [Server thread/INFO] [minecraft/GameTestServer]: All 16 required tests passed :)
GENERATOR_TASKS loaded=true checked=19
DIGITAL_MINER scan=2 unpowered=0 full=0 mined=2 team=2 wrong=0 rival=0
MINER_BATCH flowers=2 pots=2 open=4 dependent=2 filtered=2 pending=0
[04:04:24] [Server thread/INFO] [minecraft/GameTestServer]: All 19 required tests passed :)
5a7b483cbc9dd28c64091d6def2606a280d4e585b54cea159bdbbeb30430e82c  questweft_mekanism-neoforge-1.21.1-0.0.1.jar
add56c8c05f28a05dc2a97126d60b64e4279126c0ca8e946ace25d2db81bbd11  questweft-neoforge-1.21.1-0.0.1.jar
```

## Chemical task boundaries and partial dependencies

Revision 36ba3c5 extends chemicalReactions with native FTB tasks. Link an oxidizer and crystallizer to one team. The fixture sends a generic item-only Processing.record callback for the chemical production ID. A wildcard chemical task must stay at zero. Native oxidation of one coal must then give both the wildcard and the carbon filter 10 mB.

Feed the crystallizer 200 mB of clean iron slurry. The first partial credit toward a 500 mB consumption goal starts its quest. An open item-production task gains one iron crystal. A second item-production task with FTB one_started dependency on the consumption quest unlocks but waits for a new operation. Feed another 200 mB. The open task reaches two and the dependent task reaches one. These are two independent machines with directly supplied inputs, without an automated transfer between them.

The old core with SHA-256 prefix add56c8c failed the first-operation check with open=1 and dependent=1. The updated core passed both profiles below. Reproduce with the same GameTest commands, first without and then with Generators.

```text
CHEMICAL_STARTED carbon=10 consumed=200 open=1 dependent=0 unlocked=true
CHEMICAL_GUARD item=0 nativeMB=10
CHEMICAL_NEXT consumed=400 open=2 dependent=1
[04:17:12] [Server thread/INFO] [minecraft/GameTestServer]: All 16 required tests passed :)
CHEMICAL_STARTED carbon=10 consumed=200 open=1 dependent=0 unlocked=true
CHEMICAL_GUARD item=0 nativeMB=10
CHEMICAL_NEXT consumed=400 open=2 dependent=1
[04:18:40] [Server thread/INFO] [minecraft/GameTestServer]: All 19 required tests passed :)
5a7b483cbc9dd28c64091d6def2606a280d4e585b54cea159bdbbeb30430e82c  questweft_mekanism-neoforge-1.21.1-0.0.1.jar
bdcf85076ab6590ad592c31e430f97f1a7a096b4672cbdb445ac7df368f16f77  questweft-neoforge-1.21.1-0.0.1.jar
```
