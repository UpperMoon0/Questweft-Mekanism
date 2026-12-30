#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
module=../../forge-1.12.2
tools=${SERVER_ROOT:?}
export JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=2
cp=$(sed -n 's/^Classpath: //p' "$module/build/reobfJar/log.txt" | paste -sd:)
cp="$cp:$module/build/classes/java/main"
dir=$(mktemp -d "$PWD/.trial.XXXXXX")
echo "$dir"
mkdir "$dir/classes" "$dir/mods"
"$JAVA_HOME/bin/javac" -proc:none -cp "$cp" -d "$dir/classes" *.java
"$JAVA_HOME/bin/jar" cf "$dir/dev.jar" -C "$dir/classes" .
"$JAVA_HOME/bin/java" -Xmx512m -cp "$cp" net.md_5.specialsource.SpecialSource --in-jar "$dir/dev.jar" \
    --out-jar "$dir/mods/probe.jar" --srg-in "$module/build/createMcpToSrg/output.tsrg" --live
cp "$module"/build/libs/*0.0.1.jar "$dir/mods/"
mkdir -p "$dir/config/ftbquests/normal"
cp -R "$module/examples/chapters" "$dir/config/ftbquests/normal/"
echo '{version: 9}' > "$dir/config/ftbquests/normal/file.snbt"
cd "$dir"
ln -s "$tools"/{libraries,forge-*.jar,minecraft_server*.jar} .
cp "$tools"/eula.txt .
sed 's/^server-port=.*/server-port=25764/' "$tools/server.properties" > server.properties
grep -Fxq 'server-ip=127.0.0.1' server.properties
grep -Fxq 'online-mode=false' server.properties
for jar in "$tools"/mods/*.jar; do
    case $(basename "$jar") in
        questweft-create*|questweft-mekanism*|factory.jar|create.jar) continue ;;
        OFVYKsAk.jar) if [[ ${GENERATORS:-1} = 0 ]]; then continue; fi ;;
    esac
    cp "$jar" mods/
done
if [[ -n ${CORE_JAR:-} ]]; then cp "$CORE_JAR" mods/; fi
sha256sum mods/*.jar
timeout 240 "$JAVA_HOME/bin/java" -XX:TieredStopAtLevel=1 -Xms512m -Xmx1300m -jar forge-*.jar nogui > trial.log 2>&1
grep 'PARITY ' trial.log
grep -q 'PARITY PASS' trial.log
