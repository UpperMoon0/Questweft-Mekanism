# Optional Generators save recovery on Forge 1.20.1

After accepting the Minecraft EULA, run `REPO=file:///path/to/staged/core EULA_ACCEPTED=true bash tools/forge-1.20.1/transit.sh generators` from the repository root. The runner starts three offline dedicated JVMs in one isolated flat world. Both Questweft 0.0.1 mods and Mekanism 10.4.16.80 stay installed. Only the matching Mekanism Generators jar changes. The [capture](generator-restore.log.txt) used Java 17, Minecraft 1.20.1, Forge 47.4.21, the ForgeGradle development classpath and the same acceptance subscriber.

1. Create a chapter and a partially credited fission burn rate task. The fixture stores 73 progress, a threshold of 1,500, 180 ticks, a seven-tick grace, HIGHEST aggregation and RADIUS 33 in the overworld. The opaque casing filter exercises preservation of an old nonmatching value. Normal structure readings use an empty filter. Seed an unrelated QIO objective at four.
2. Boot without Generators. Require a dormant `MissingProviderTask`, the original type and configuration, zero automatic polling and no effect from submission. Change the unrelated QIO progress to six. Mark FTB Quests dirty, call its save method and flush the server. Check the rewritten chapter's modification time and digest.
3. Reinstall Generators. Verify the original chapter, quest and task IDs, a live `MeasurementTask`, every configured field, 73 progress and six QIO units. Save again and compare all three chapter files byte for byte.

The core's existing missing-provider fallback handled the optional submodule. No special dummy registration is required in the Mekanism adapter. The test seeds progress directly to isolate persistence and does not simulate burn-rate credit.
