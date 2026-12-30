# Questweft Mekanism workshop

Use a disposable world with the [matching dependencies](../README.md). See the [shared chapter imports and native editor captures](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/evidence/pantry/README.md) for the tested builds. The import check covers the task definition and editor display. The loose SNBT files beside this guide are task fragments for manual editing.

## Install one chapter

Start once to create the quest book, stop the server and back up the world and configuration. Copy only the entry for your version into the server instance. In single-player use the instance's config folder. Check the existing book for IDs starting with `6130` before copying. Never overwrite quests or reuse IDs already assigned to other tasks.

| Target | Copy | Destination |
|---|---|---|
| Forge 1.12.2 | [Entire 61300000 folder](legacy/61300000) | `config/ftbquests/normal/chapters/` |
| Forge 1.16.5, 1.20.1 and NeoForge 1.21.1 | [6130000000000000.snbt](snbt/6130000000000000.snbt) | `config/ftbquests/quests/chapters/` |

On Forge 1.12.2 also add `"61300000"` exactly once to the `index` list in `config/ftbquests/normal/chapters/index.snbt`. Preserve the other chapter IDs. If your pack uses another quest mode, replace `normal` with its active folder in both paths. In a fresh instance with no existing chapters, copy the [sample index](legacy/index.snbt) alongside the chapter folder or create it with `{ index: ["61300000"] }`. The chapter folder itself contains `chapter.snbt` and one file per quest. Individual quests need no separate index.

Restart and open the chapter in edit mode. Check the task type `questweft_mekanism:machine_active`, scope `LINKED`, aggregation `HIGHEST`, minimum 1, duration 100 and zero grace. Give the chapter a display title in the editor if your version uses separate localization. Stop if a task is missing or the server logs a load error. Check dependencies and restore the backup before retrying.

## Play through

Use the Quest Linker on both team placements. Confirm both appear in `/questweft links`. Keep one member online. At 20 TPS, 100 ticks take five seconds.

Link two Energized Smelters. Supply energy and enough ore to keep one active for 100 ticks. Cut the power and let its buffer drain to check that inactivity interrupts the timer.

To require actual completed operations choose machine_processing and link the smelter. For a block filter use the ID in the target registry. Legacy machineblock metadata and modern block paths differ.

Before completion, unload one linked chunk and check that the timed streak breaks. A rival team without links should get no credit. Repeat with a fresh team after a restart to check that the definitions persisted. Record the build hashes, upstream versions, logs and actual results before adopting the chapter.

## Move between versions

The first task uses legacy `uid` **61300011** and modern `id` **6130000000000011**. Recreate the objective in the destination editor and map references to the saved task IDs. See [fields and migration](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/migration.md) for conversion examples and [ownership](https://github.com/UpperMoon0/Questweft/blob/feat/initial-implementation/docs/scopes.md) for link failures.
