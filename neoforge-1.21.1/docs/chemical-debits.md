# Chemical processing on NeoForge 1.21.1

Revision b00a28e added the five tasks in the table below. The iron trial adds two more, bringing the port to 64 base tasks and 19 more with Mekanism Generators. Keep the five [example tasks](../examples/chemical-debits.snbt) open together, give them unique IDs and link each machine to one team. Use mB for all five targets. The chemical ID goes in `output` even on consumption objectives. Use `input` for a consumed item if the recipe takes one. An empty field accepts any eligible material. The picker lists registered chemicals, including ones with no matching recipe for that machine.

| Task | Server event | Reproduction |
| --- | --- | --- |
| `infusion_consumed` | Positive tank debit and item conversion at the end of a metallurgic infusion, including an infusing factory lane | Infuse copper once in the standalone machine and twice in a basic factory using redstone. Expect 30 mB and three alloys. |
| `pigment_extracted` | Pigment tank increase with an extractor item debit | Extract one red dye. Expect 256 mB of red pigment. |
| `pigment_used` | Positive pigment debit at completion of a painting recipe | Move that pigment to a painting machine with one white wool. Expect 256 mB used and one red wool. |
| `slurry_consumed` | Dirty slurry debit with water consumption and positive washer output | Start 40 mB dirty iron with 4 mB water. Expect zero. Replace the water with 200 mB and finish washing. Expect 40 mB. |
| `slurry_washed` | Clean slurry produced in the same washer transaction | The 40 mB clean iron remains credited after draining the tank. |

`chemical_production` and `chemical_consumption` retain their oxidizer and crystallizer semantics. A stale recipe field is dropped for chemical tasks. A stale item input is dropped on both washer tasks. The [server fixture](../src/acceptance/java/dev/nstut/questweft/mekanism/MekanismGameTest.java) saves and inspects these fields, rejects bread as an extractor input for the actual dye operation and tracks the unlinked team's totals. It moves the pigment manually. This does not establish end-to-end ore provenance, depletion or conversion on other machines. A debit requires a measured decrease in the matched tank. For per-tick usage, an interrupted operation can spend reagents before any final product exists.

The [Mekanism 10.7.20.86 sources](https://modmaven.dev/mekanism/Mekanism/1.21.1-10.7.20.86/Mekanism-1.21.1-10.7.20.86-sources.jar) show the slot and tank maintenance around `RecipeCacheLookupMonitor.updateAndProcess` in TileEntityChemicalWasher and TileEntityPigmentExtractor. Only that call is measured. ItemStackConstantChemicalToObjectCachedRecipe and TwoInputCachedRecipe use different reagent schedules. The hybrid hook checks the intermediate useResources call and the final finishProcessing call separately. The final debit requires consumed and produced item counts and a reagent quantity divisible across operations.

## Dedicated tests

Follow the [versioned build instructions](qio-route.md#verified-build) with cached dependencies, Java 21, NeoForge 21.1.240, Minecraft 1.21.1, core and adapter 0.0.1 and a disposable world. The normal build passed 21 JVM tests. The two default dedicated profiles emitted the following lines with and without matching Generators.

```text
INFUSION standalone=10 factory=20 team=30 wrong=0 rival=0
WASHER water=4/200 dirty=40 clean=40 wrong=0 rival=0
PIGMENT red=256 painted=256 wool=1 wrongItem=0 rival=0
SMELTER_UNLOCK finalFE=4000 dependent=0 open=1
FACTORY_ENERGY joules=20000 laneJ=50 feEnabled=true ratio=2.5 creditedFE=8000 rival=0
[04:44:47] [Server thread/INFO] [minecraft/GameTestServer]: All 16 required tests passed :)
[04:47:13] [Server thread/INFO] [minecraft/GameTestServer]: All 19 required tests passed :)
acb2bf77fb3853bfdc2949b483b3d5c2aebbbf3d3412c3ef8ac26f313c0a2571  questweft_mekanism-neoforge-1.21.1-0.0.1.jar
8db96cc9a18ed5533c7c5899756c55a2515a16a95d09e568e3057dcfdc5ade19  questweft-neoforge-1.21.1-0.0.1.jar
```

### Changed and disabled FE conversion

In an isolated checkout of the same sources without Generators, copy the normally generated `neoforge-1.21.1/run/gametest/config/Mekanism/general.toml`. Set `feConversionRate = 4.0` with `blacklistForge = false`. Start the acceptance server. Stop it before setting `blacklistForge = true` and starting the same profile again. The test compares positive lane debits against independent energy container deltas and Mekanism's conversion API, including a forced power loss. This is a startup configuration test. It does not change rates on a running server.

For the two lanes, 400 separate 50 J debits converted to 12 FE each at the new rate. Converting all 20,000 J in one calculation would overcount by 200 FE. Disabling FE left native work intact while suppressing both energy credits. Selected console output follows.

```text
FACTORY_ENERGY joules=20000 laneJ=50 feEnabled=true ratio=4.0 creditedFE=4800 rival=0
SMELTER_UNLOCK finalFE=2400 dependent=0 open=1
[04:50:43] [Server thread/INFO] [minecraft/GameTestServer]: All 16 required tests passed :)
SMELTER_UNLOCK finalFE=0 dependent=0 open=1
FACTORY_ENERGY joules=20000 laneJ=50 feEnabled=false ratio=4.0 creditedFE=0 rival=0
[04:52:34] [Server thread/INFO] [minecraft/GameTestServer]: All 16 required tests passed :)
```

## Iron from ore through a basic purifying factory

The additional `questweft_mekanism:gas_consumed` task counts mB of reagent actually consumed by the Chemical Dissolution Chamber, Chemical Injection Chamber, Purification Chamber, Osmium Compressor and corresponding assisted factories. Select the reagent ID in `output` and optionally the matching ore or intermediate in `input`. The `questweft_mekanism:slurry_produced` task is for the positive chemical output of a Chemical Dissolution Chamber when the item count drops. It accepts the same two filters. Neither task has a recipe-ID filter.

The chamber measures the recipe call between refills and ejection. `CachedRecipe.process` in Mekanism 10.7.20.86 calls `useResources` on intermediate ticks and `finishProcessing` on completion. The adapter checks the lane's own call before and after, including a tank shared between factory lanes. A zero delta, external refill or stalled operation adds nothing. The first completed product, final chemical debit and paid energy debit share one operation token. An intermediate chemical debit can legitimately unlock a task before completion. The spent amount can vary under the server's randomized usage setting.

The `ironChain` test starts with one iron ore and sulfuric acid. It transfers 1,000 mB of dirty iron to the washer with 5,000 mB water. It takes only 200 mB of the clean result for a crystal and checks the 800 mB remainder. Hydrogen chloride converts the crystal into a shard, oxygen turns it into a clump in a basic purifying factory, and crushing, enrichment and smelting yield an iron ingot. Both assisted machines start on 8 mB, pause at zero energy, receive fresh reagent while stopped and then resume. The test compares additions minus remaining tank contents to the owning team's totals. A wrong item and an unlinked team must receive zero. The six item products include the intermediate items and one final ingot.

The test moves the actual stacks and relinks each machine programmatically. It does not infer the origin of an arbitrary player-supplied intermediate. Compression and parallel assisted gas use are outside this iron trial. The existing infusion trial separately covers two concurrent infusing factory lanes.

### Dedicated iron trial evidence

With the same Java, Minecraft, NeoForge and Mekanism versions as above and refreshed 0.0.1 jars, 22 JVM tests passed before the dedicated launch. The GameTest-only fixture is excluded from the production jar. In the first line, ore is the remaining input count. The paired quantities compare tank changes with team progress. The first two item conversions were a standalone injection and a factory purification. The last three standalone operations were crushing, enrichment and smelting.

```text
ORE_DISSOLVE ore=0 acid=97/97 dirty=1000/1000
ORE_ASSIST hydrogen_chloride partial=8 spent=177 team=177 wrong=0 rival=0
ORE_ASSIST oxygen partial=8 spent=191 team=191 wrong=0 rival=0
ORE_CHAIN cleanLeft=800 products=6 standalone=4 factory=1
[05:10:33] [Server thread/INFO] [minecraft/GameTestServer]: All 16 required tests passed :)
BUILD SUCCESSFUL in 2m 37s
f34c26c8bfa12ef59ae8a80db0d635ddbc1854c17ffee20100f3b18054429642  questweft_mekanism-neoforge-1.21.1-0.0.1.jar
daf46a56fe4f570eae8ba302ed486c71a83ff9b32fba90d9ed73f787414c8560  questweft-neoforge-1.21.1-0.0.1.jar
```

### Generators reformation trial

Add `-PwithGenerators` to the acceptance run to exercise
[three additional GameTests](../src/generatorTest/java/dev/nstut/questweft/mekanism/GeneratorGameTest.java).
The fission reactor starts with 10,000 mB water and 5 mB fuel. The test pauses
the reactor, checks the unchanged fuel while stopped, then resumes to depletion
and measures 5 mB of waste. A separate turbine takes 10,000 mB steam and
produces stored energy. The fusion frame ignites with a filled hohlraum and
direct test energy, then stops after fuel runs out.

Removing the control rod, rotational complex or fusion frame block invalidates
the corresponding metric identity. Restoring each block allows the team to
measure the formed machine again. The interior repairs request a native
`Structure.runUpdate` if still unformed, as in Mekanism's casing interaction.
Each measurement uses a fresh linked team and an unlinked rival. This does
not test automatic repair without interaction, fuel provenance, continuous
cooling or steam transfer between the two machines.

```text
TURBINE steamUsed=296 joules=427
ORE_DISSOLVE ore=0 acid=90/90 dirty=1000/1000
TURBINE blades=6 team=6 rival=0 broken=1 repaired=1
FISSION fuel=5 pausedRemaining=2 waste=5 team=5 rival=0 broken=1 repaired=1
FUSION ignited=1 depleted=1 broken=1 repaired=1 team=1 rival=0
ORE_ASSIST hydrogen_chloride partial=8 spent=168 team=168 wrong=0 rival=0
ORE_ASSIST oxygen partial=8 spent=176 team=176 wrong=0 rival=0
ORE_CHAIN cleanLeft=800 products=6 standalone=4 factory=1
[05:14:56] [Server thread/INFO] [minecraft/GameTestServer]: All 19 required tests passed :)
BUILD SUCCESSFUL in 1m 3s
```
