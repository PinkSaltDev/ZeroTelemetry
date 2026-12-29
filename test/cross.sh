#!/bin/sh
# In-game screen on stand-ins for: plain obfuscation, Fabric, 1.19-style and 26.x-style runtimes.
set -eu
cd "$(dirname "$0")/.."
AGENT="$PWD/out/ZeroTelemetry.jar"
for set in obf fabric old new newest watched; do
    dir="out/compat/$set"; home="$PWD/$dir/home"
    mkdir -p "$dir/classes" "$home/.zerotelemetry/mappings"
    [ -d "test-compat/$set/mappings" ] && cp test-compat/$set/mappings/* "$home/.zerotelemetry/mappings/"
    # Never reach the network from a test.
    : > "$home/.zerotelemetry/no-mapping-download"
    javac --release 17 -d "$dir/classes" $(find test-compat/$set -name '*.java') test/CrossUi.java
    cp test-compat/$set/version.json "$dir/classes/"
    extra=""; [ "$set" = fabric ] && extra="net.fabricmc.loader.impl.launch.knot.KnotClient"
    java -Duser.home="$home" -Dzerotelemetry.windowWait=100 -javaagent:"$AGENT" -cp "$dir/classes" CrossUi "$set" $extra
    [ "$set" = watched ] || grep -q "button added to Options" "$home/.zerotelemetry/compat-report.txt"
done
echo "PASS compatibility report written for every runtime"
