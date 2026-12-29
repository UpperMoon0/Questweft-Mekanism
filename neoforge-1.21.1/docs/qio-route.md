# QIO dispatch and transporter arrival on NeoForge 1.21.1

Copy the [three task fragments](../examples/qio-route.snbt) into a quest with unused IDs. Allow all three tasks to start together. Link the importer, exporter and last logistical transporter to the same team. Set **Output** to an item ID to filter, or leave it empty to sum all accepted items. Each count is in items. These are cumulative unless a window is set.

| Task | Linked block | Event that advances it |
| --- | --- | --- |
| `qio_import` | QIO Importer | After the frequency accepts a quantity, the adjacent inventory returns the same type, components and amount on executed extraction. |
| `qio_export` | QIO Exporter | The frequency removes the amount accepted for dispatch to an inventory or transporter. |
| `transporter_delivery` | Final logistical transporter | The destination accepts all or part of a stack. Internal hops and returns home are excluded. |

An item can satisfy each boundary once on the same trip. A new trip through a loop can count again. The tasks do not prove net production, unique parcels or consumption. Transporters may reroute after dispatch. A linked exporter can advance even if a different team owns the last segment. A shared QIO frequency does not link its machines for you.

## Reproduce

1. Use a powered game world with a QIO drive and private frequency. Put nine bread in a barrel behind a filterless importer. Enable filterless export into a second barrel filled with stone. The import task advances by nine while both outbound tasks remain at zero.
2. Replace one stack of stone by 61 bread. After a few export cycles that slot holds 64. Six bread remain in QIO and only the export task gains three.
3. Add a new empty barrel one block farther along, and replace the original receiving barrel with the linked transporter. To avoid racing the link, disable export while building. Restart export. Six bread reach the new barrel, export reaches nine and delivery reaches six.

The [server fixture](../src/acceptance/java/dev/nstut/questweft/mekanism/MekanismGameTest.java) extends `qioFrequencyScope` with this route. It sets the frequency and links programmatically, checks the actual FTB ledger up to a target of 100 to detect overcredit, and checks a second team's ledger and a mismatched iron filter. It also observes the core API independently. No player input is simulated. The two deterministic private frequency owners are separate from the FTB teams.

The [pinned Mekanism sources](https://modmaven.dev/mekanism/Mekanism/1.21.1-10.7.20.86/Mekanism-1.21.1-10.7.20.86-sources.jar) expose these boundaries in `TileEntityQIOImporter.tryImport`, `TileEntityQIOExporter.EfficientEjector.eject` and `LogisticalTransporterBase.onUpdateServer`. The fixture uses standard handlers. A nonconforming inventory can invalidate the upstream simulation. The import hook withholds credit when extraction disagrees. It cannot reverse upstream inventory changes. Chunk crossings, restarts while in transit, failed home returns and other Mekanism releases remain outside this test.

## Verified build

Implementation `4e97f11` against Questweft core `05edba1`, all version 0.0.1. NeoForge 21.1.240, Minecraft 1.21.1, Mekanism 10.7.20.86, FTB Quests 2101.1.42, Library 2101.1.41 and Teams 2101.1.12. With Java 21 and the dependency cache populated, point REPO at a local Maven repository containing the matching core and run from the checkout root.

```sh
./gradlew --offline --max-workers=1 -PquestweftMaven="$REPO" :neoforge-1.21.1:build
./gradlew --offline --max-workers=1 -PquestweftMaven="$REPO" -Pacceptance :neoforge-1.21.1:runGameTestServer
./gradlew --offline --max-workers=1 -PquestweftMaven="$REPO" -Pacceptance -PwithGenerators :neoforge-1.21.1:runGameTestServer
```

All 19 JVM tests passed. GameTests passed without Generators (16/16), then with matching Generators (19/19). The disposable development save had previously run with Generators. NeoForge reported the missing optional mod on the first run. The server's automatic public-key fetch failed in the offline environment. Neither run needed a login. Selected console lines and the non-test runtime JAR digest follow.

```text
9589091c7952033e5e6da0b10c8902c02b4a4ee44d810b3aa9f4a1b47190c241  neoforge-1.21.1/build/libs/questweft_mekanism-neoforge-1.21.1-0.0.1.jar
QIO_ROUTE blocked=0 partial=3 imported=9 exported=9 delivered=6 destination=6 team=9/9/6 wrong=0 rival=0
[19:23:14] [Server thread/INFO] [minecraft/GameTestServer]: All 16 required tests passed :)
BUILD SUCCESSFUL in 1m 12s
QIO_ROUTE blocked=0 partial=3 imported=9 exported=9 delivered=6 destination=6 team=9/9/6 wrong=0 rival=0
[19:24:30] [Server thread/INFO] [minecraft/GameTestServer]: All 19 required tests passed :)
BUILD SUCCESSFUL in 1m 12s
```
