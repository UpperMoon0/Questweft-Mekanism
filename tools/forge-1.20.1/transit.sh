#!/usr/bin/env bash
# Run from the repository root, with the matching staged Questweft 0.0.1 Maven URI.
set -euo pipefail
: "${REPO:?Set REPO to the matching staged core Maven URI}"
[[ ${EULA_ACCEPTED:-} == true ]] || { echo 'Accept the Minecraft EULA before this disposable offline test.' >&2; exit 1; }
root=$PWD
mkdir -p "$root"/forge-1.20.1/build
scratch=$(mktemp -d "$root"/forge-1.20.1/build/transit-XXXXXX)
echo "Test files and logs retained in $scratch"
mkdir "$scratch/forge-1.20.1"
cp -r gradle gradlew LICENSE "$scratch/"
cp -r forge-1.20.1/{build.gradle,settings.gradle,src} "$scratch/forge-1.20.1/"
cd "$scratch"
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -XX:ActiveProcessorCount=2 -Xmx1900m"
gradle=(./gradlew -p forge-1.20.1 --max-workers=2 "-PquestweftMaven=$REPO" -Pacceptance)
"${gradle[@]}" processResources
meta=forge-1.20.1/build/resources/main/META-INF/jarjar/metadata.json
[[ ! -f $meta ]] || mv "$meta" "$scratch/metadata.json"
world=forge-1.20.1/build/run-server
mkdir -p "$world/config/ftbquests/quests"
cp -r "$root/docs/evidence/1.20.1/examples/chapters" "$world/config/ftbquests/quests/"
echo eula=true > "$world/eula.txt"
cat > "$world/server.properties" <<'PROPS'
server-ip=127.0.0.1
server-port=25698
online-mode=false
level-type=minecraft:flat
generate-structures=false
generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}
PROPS
for phase in before after; do
    echo "$phase" > "$world/questweft-transit-test"
    "${gradle[@]}" runServer -x downloadAssets -x processResources > "$phase.log" 2>&1
    grep 'TRANSIT_' "$phase.log"
    grep -q "TRANSIT_PASS $phase" "$phase.log"
done
