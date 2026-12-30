# Installed Generators removal on NeoForge 1.21.1

Use Java 21 on Linux, a stopped NeoForge 21.1.240 server installation with libraries, and its mods directory containing Architectury, FTB Library, Quests and Teams and Mekanism 10.7.20.86. Supply runtime JARs for core, this adapter and matching Mekanism Generators. The runner creates a new directory under the current directory, links only the installed libraries, copies selected mods and compiles a test-only server mod. It uses one offline loopback server at a time, one CPU, a 2 GiB heap and a fresh world. Use the last flag only after accepting the Minecraft EULA.

```sh
python3 /path/to/tools/generators-1.21.1/run.py "$SERVER" "$CORE" "$ADAPTER" "$GENERATORS" 25756 --accept-eula
```

The fixture creates a chapter in FTB with 19 Generators objectives and one Mekanism energy stock control. It assigns distinct partial progress to a deterministic offline team, saves and stops. The next start removes only the Generators JAR. The fixture loads all original IDs and verifies inert placeholders, an active control, progress, scope, duration and grace. It forces another FTB save. The third start restores the same JAR and checks every original task type and progress. The runner compares the complete chapter SHA-256 after each shutdown. Inspect author.log, absent.log and restore.log in the printed temporary directory.

These checks exercise installed dedicated servers, native FTB serialization and a clean restart. The fixture sets up the tasks and progress programmatically. Client presentation, progress earned by a reactor, player logins and removing mods while the server runs are outside this test.

## Recorded run

Adapter revision 9455d2e passed all three starts. The [runtime hashes and measurements](results.txt) identify the exact core, adapter and dependencies. The last field on each phase line is the chapter digest after process exit. The server warned of the missing Generators module during the middle start. Initial flat-world generation used default layers after a missing-layers diagnostic. The automatic Mojang public key request failed on the offline server. All three servers saved and shut down normally.
