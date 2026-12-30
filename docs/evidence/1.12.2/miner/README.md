# Forge 1.12.2 Digital Miner

The miner_output task counts drops inserted into the miner's 27 storage slots. Use an item output filter such as minecraft:redstone. A single mining action uses one token even if it returns several drops. Existing stock and external changes to the inventory never contribute.

## Commit boundary

In the pinned Mekanism 9.8.3 build KIzASRO5, javap -p -c on mekanism.common.tile.TileEntityDigitalMiner shows onUpdate obtaining potential drops at offset 565. Branches after canInsert (573) and setReplace (584) skip the insertion when either fails. The only add(List) call is at 595, before auto-eject at 681. The add method iterates 27 slots and either sets an empty slot at 75 or grows a matching stack at 114. The transformer measures per-slot increases immediately around that original invocation. It leaves other inventory mutations alone. The ASM test checks exact location, descriptor and repeat transformation on the pinned class.

## Dedicated trial

The [result](trial.txt) uses Forge 14.23.5.2864, Zulu 8u514 and MIT 0.0.1 binaries. All 13 adapter tests passed. A real miner searched a two-block field of redstone ore with full storage. At tick 20 both ores remained and all tasks stayed at zero. The fixture then made one output slot available with seven pre-existing redstone. The first ore added four dust and the second added five. The always-open task reached nine. The dependent task counted only the second drop of five. A rival team and a diamond filter both stayed at zero. The fixture replenished power and cleared delay to exercise the real commit path quickly. It did not measure normal mining speed. The log excerpt stops at the first passing assertion.

Run from the adapter checkout with JAVA_HOME set to the JDK, SERVER_ROOT pointing at the disposable install, CORE_MAVEN at the staged Maven directory and CORE_JAR at its matching core release jar with minedBatch support. Leave loopback port 25773 free.

```bash
(cd forge-1.12.2 && bash gradlew --offline --no-daemon --max-workers=1 -PquestweftMaven="file://$CORE_MAVEN" build)
bash tools/forge-1.12.2/miner/run.sh
```
