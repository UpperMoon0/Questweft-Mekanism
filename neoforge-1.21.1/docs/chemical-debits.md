# Chemical processing on NeoForge 1.21.1

Revision b00a28e adds five task IDs to this port. It supplies 62 base tasks and 19 more with Mekanism Generators. Keep the five [example tasks](../examples/chemical-debits.snbt) open together, give them unique IDs and link each machine to one team. Use mB for all five targets. The chemical ID goes in `output` even on consumption objectives. Use `input` for a consumed item if the recipe takes one. An empty field accepts any eligible material. The picker lists registered chemicals, including ones with no matching recipe for that machine.

| Task | Server event | Reproduction |
| --- | --- | --- |
| `infusion_consumed` | Positive tank debit and item conversion at the end of a metallurgic infusion, including an infusing factory lane | Infuse copper once in the standalone machine and twice in a basic factory using redstone. Expect 30 mB and three alloys. |
| `pigment_extracted` | Pigment tank increase with an extractor item debit | Extract one red dye. Expect 256 mB of red pigment. |
| `pigment_used` | Positive pigment debit at completion of a painting recipe | Move that pigment to a painting machine with one white wool. Expect 256 mB used and one red wool. |
| `slurry_consumed` | Dirty slurry debit with water consumption and positive washer output | Start 40 mB dirty iron with 4 mB water. Expect zero. Replace the water with 200 mB and finish washing. Expect 40 mB. |
| `slurry_washed` | Clean slurry produced in the same washer transaction | The 40 mB clean iron remains credited after draining the tank. |

`chemical_production` and `chemical_consumption` retain their oxidizer and crystallizer semantics. A stale recipe field is dropped for chemical tasks. A stale item input is dropped on both washer tasks. The [server fixture](../src/acceptance/java/dev/nstut/questweft/mekanism/MekanismGameTest.java) saves and inspects these fields, rejects bread as an extractor input for the actual dye operation and tracks the unlinked team's totals. It moves the pigment manually. This does not establish end-to-end ore provenance, depletion or conversion on other machines. The hybrid hooks require a positive chemical debit at the final recipe call. Recipes using variable per-tick reagents outside that call do not qualify.

The [Mekanism 10.7.20.86 sources](https://modmaven.dev/mekanism/Mekanism/1.21.1-10.7.20.86/Mekanism-1.21.1-10.7.20.86-sources.jar) show the slot and tank maintenance around `RecipeCacheLookupMonitor.updateAndProcess` in TileEntityChemicalWasher and TileEntityPigmentExtractor. Only that call is measured. ItemStackConstantChemicalToObjectCachedRecipe and TwoInputCachedRecipe use different reagent schedules. The hybrid hook records the final call's measured delta when the consumed and produced item counts and reagent quantity divide evenly across operations.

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
