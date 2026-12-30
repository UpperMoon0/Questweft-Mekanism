#!/usr/bin/env bash
# Only an offline, disposable copy of an installed, EULA-accepted Forge server.
set -euo pipefail
here=$(realpath "$(dirname "$0")")
base=$(realpath "$here/../../..")
server=$(realpath "${1:?clean Forge 36.2.42 server directory with matched dependencies}")
out=$(realpath -m "${2:?new empty output directory}")
core=$(realpath "${3:?Questweft core jar}")
shift 3
grep -qx 'eula=true' "$server/eula.txt"
test ! -e "$server/world"
mkdir "$out"
mkdir "$out/forge-1.16.5"
if [[ -f "$base/gradle/core.gradle" ]]; then
    mkdir "$out/gradle"
    cp "$base"/gradle/*.gradle "$out/gradle/"
fi
cp "$base/LICENSE" "$out/"
cp -r "$base"/forge-1.16.5/{build.gradle,settings.gradle,src} "$out/forge-1.16.5/"
cp "$here/"*.java "$out/forge-1.16.5/src/main/java/dev/nstut/questweft/"
bash "$base/gradlew" -p "$out/forge-1.16.5" --max-workers=2 "$@" reobfJar
mkdir "$out/server"
cp -r "$server"/{forge-1.16.5-36.2.42.jar,minecraft_server.1.16.5.jar,eula.txt,libraries} "$out/server/"
cd "$out/server"
mkdir mods
cp "$server"/mods/{architectury*,ftb-*,item-filters*,Mekanism.jar} mods/
cp "$out"/forge-1.16.5/build/libs/questweft-mekanism-forge-1.16.5-0.0.1.jar "$core" mods/
if [[ -n ${GENERATORS:-} ]]; then cp "$GENERATORS" mods/; fi
sha256sum mods/*.jar >../mods.sha256
cat >server.properties <<'PROPERTIES'
server-ip=127.0.0.1
server-port=0
online-mode=false
view-distance=3
level-type=flat
generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"structures":{"structures":{}}}
generate-structures=false
level-seed=1048576
spawn-protection=0
spawn-monsters=false
enable-rcon=false
enable-query=false
PROPERTIES
mkdir -p config/ftbquests/quests/chapters
echo "{ version: 13 }" >config/ftbquests/quests/data.snbt
cp "$base"/docs/evidence/1.16.5/chapters/*.snbt config/ftbquests/quests/chapters/
touch disposable-only
if [[ -n ${Q16_FLAT:-} ]]; then
    python3 -B "$Q16_FLAT" world
    sed -i 's/^level-type=flat/level-type=default/;/^generator-settings=/d' server.properties
fi
options=()
if [[ -n ${Q16_ENERGY:-} ]]; then
    case "$Q16_ENERGY" in
        changed) blacklist=false ;;
        disabled) blacklist=true ;;
        *) echo "Q16_ENERGY must be changed or disabled" >&2; exit 2 ;;
    esac
    mkdir -p config/Mekanism
    cat >config/Mekanism/general.toml <<TOML
[general.energy_conversion]
blacklistForge = $blacklist
JoulePerForgeEnergy = "4"
ForgeEnergyPerJoule = "0.25"
TOML
    options=("-Dq16.energy=$Q16_ENERGY")
elif [[ ${Q16_NETWORKS:-} == 1 ]]; then
    options=(-Dq16.networks=true)
elif [[ ${Q16_ORE:-} == 1 ]]; then
    options=(-Dq16.ore=true)
elif [[ ${Q16_LINES:-} == 1 ]]; then
    options=(-Dq16.lines=true)
elif [[ -z ${GENERATORS:-} ]]; then
timeout 240s "$JAVA8/bin/java" -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx960m -Dq16.checkpoint=true -jar forge-1.16.5-36.2.42.jar nogui >../checkpoint.log 2>&1
    grep 'Q16_SAVED' ../checkpoint.log
    cp world/ftbquests/7bbdb0b1-1967-335b-be5d-3c1a10fe3328.snbt ../checkpoint.snbt
    options=(-Dq16.resume=true)
fi
timeout 240s "$JAVA8/bin/java" -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx960m "${options[@]}" -jar forge-1.16.5-36.2.42.jar nogui >../run.log 2>&1
grep 'Q16_' ../run.log
grep -q 'Q16_PASS' ../run.log
if [[ -n ${Q16_ENERGY:-} ]]; then
    grep -q "Q16_PASS conversion $Q16_ENERGY" ../run.log
elif [[ ${Q16_NETWORKS:-} == 1 ]]; then
    grep -q "Q16_PASS networks" ../run.log
elif [[ ${Q16_ORE:-} == 1 ]]; then
    grep -q "Q16_PASS ore" ../run.log
elif [[ ${Q16_LINES:-} == 1 ]]; then
    grep -q 'Q16_PASS lines' ../run.log
else
    test "$(grep -c Q16_EXAMPLE ../run.log)" = 3
fi
grep -q 'Stopping server' ../run.log
