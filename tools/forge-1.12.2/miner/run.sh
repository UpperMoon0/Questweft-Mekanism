#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
module=${MODULE:-../../forge-1.12.2}
root=${SERVER_ROOT:?}
export JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1"
dir=$(mktemp -d "$PWD/.trial.miner.XXXXXX")
echo "$dir"
mkdir "$dir/classes" "$dir/mods"
touch "$dir/miner-test"
cp=$(sed -n 's/^Classpath: //p' "$module/build/reobfJar/log.txt" | paste -sd:)
cp="$cp:$module/build/classes/java/main"
"$JAVA_HOME/bin/javac" -proc:none -cp "$cp" -d "$dir/classes" miner/*.java
"$JAVA_HOME/bin/jar" cf "$dir/dev.jar" -C "$dir/classes" .
"$JAVA_HOME/bin/java" -Xmx512m -cp "$cp" net.md_5.specialsource.SpecialSource --in-jar "$dir/dev.jar" \
    --out-jar "$dir/mods/probe.jar" --srg-in "$module/build/createMcpToSrg/output.tsrg" --live
cp "$module"/build/libs/*-0.0.1.jar "$dir/mods/"
cp "$root"/mods/{ftb-library-*,ftb-quests-*,item-filters-*,Ce6I4WUE}.jar "${CORE_JAR:?}" "$dir/mods/"
cd "$dir"
ln -s "$root"/{libraries,forge-*.jar,minecraft_server*.jar} .
cp "$root"/eula.txt .
printf '%s\n' server-ip=127.0.0.1 server-port=25773 online-mode=false level-name=world level-type=FLAT level-seed=1122 view-distance=3 generate-structures=false difficulty=0 snooper-enabled=false > server.properties
sha256sum mods/*.jar
timeout 240 "$JAVA_HOME/bin/java" -Xmx1g -jar forge-*.jar nogui > trial.log 2>&1
grep 'MINER ' trial.log
grep -q 'MINER PASS' trial.log
