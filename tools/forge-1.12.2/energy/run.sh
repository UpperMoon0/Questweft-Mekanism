#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
module=${MODULE:-../../forge-1.12.2}
root=${SERVER_ROOT:?}
export JAVA_TOOL_OPTIONS="-XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -Dsun.net.client.defaultConnectTimeout=2000 -Dsun.net.client.defaultReadTimeout=2000"
dir=$(mktemp -d "$PWD/.trial.energy.XXXXXX")
echo "$dir"
mkdir "$dir/classes" "$dir/mods"
touch "$dir/power-test"
cp=$(sed -n 's/^Classpath: //p' "$module/build/reobfJar/log.txt" | paste -sd:)
cp="$cp:$module/build/classes/java/main"
"$JAVA_HOME/bin/javac" -proc:none -cp "$cp" -d "$dir/classes" energy/*.java
"$JAVA_HOME/bin/jar" cf "$dir/dev.jar" -C "$dir/classes" .
"$JAVA_HOME/bin/java" -Xmx512m -cp "$cp" net.md_5.specialsource.SpecialSource --in-jar "$dir/dev.jar" \
    --out-jar "$dir/mods/probe.jar" --srg-in "$module/build/createMcpToSrg/output.tsrg" --live
cp "$module"/build/libs/*-0.0.1.jar "$dir/mods/"
cp "$root"/mods/{ftb-library-*,ftb-quests-*,item-filters-*,Ce6I4WUE,OFVYKsAk}.jar "${CORE_JAR:?}" "$dir/mods/"
cd "$dir"
ln -s "$root"/{libraries,forge-*.jar,minecraft_server*.jar} .
cp "$root"/eula.txt .
printf '%s\n' server-ip=127.0.0.1 server-port=25775 online-mode=false level-name=world level-type=FLAT level-seed=1122 view-distance=3 generate-structures=false difficulty=0 snooper-enabled=false > server.properties
sha256sum mods/*.jar
for disabled in false true; do
    mkdir "$disabled"
    (
        cd "$disabled"
        ln -s ../{libraries,forge-*.jar,minecraft_server*.jar,mods} .
        cp ../{server.properties,eula.txt,power-test} .
        mkdir config
        printf 'general {\n    B:BlacklistForgePower=%s\n    D:ForgeToJoules=0.25\n    D:JoulesToForge=4.0\n}\n' "$disabled" > config/mekanism.cfg
        timeout 420 "$JAVA_HOME/bin/java" -Ddisabled="$disabled" -Xmx1g -jar forge-*.jar nogui > trial.log 2>&1
        grep 'POWER ' trial.log
        grep -q 'POWER PASS' trial.log
    )
done
