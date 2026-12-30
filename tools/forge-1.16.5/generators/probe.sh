set -euo pipefail
server=$(realpath "$1")
out=$(realpath -m "$2")
mkdir -p "$out/classes/META-INF"
cp=$(find -L "$server/libraries" "$server/mods" -name '*.jar' -printf '%p:')
"$JAVA8/bin/javac" -proc:none -cp "$cp" -d "$out/classes" "$(dirname "$0")/GeneratorProbe.java"
cat >"$out/classes/META-INF/mods.toml" <<'TOML'
modLoader="javafml"
loaderVersion="[36,37)"
license="MIT"
[[mods]]
modId="q16generatortest"
version="0.0.1"
displayName="Disposable generator observer"
TOML
"$JAVA8/bin/jar" cf "$out/q16generatortest.jar" -C "$out/classes" .
