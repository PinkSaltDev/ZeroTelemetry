#!/bin/sh
set -eu
cd "$(dirname "$0")"
./build.sh
rm -rf out/test out/test-home
mkdir -p out/test out/test-home
javac --release 17 -cp out/ZeroTelemetry.jar -d out/test $(find stubs test-ui test-obf -name '*.java') test/*.java
JAVA="$(command -v java)"
HOME_TEST="$PWD/out/test-home"
AGENT="$PWD/out/ZeroTelemetry.jar"
CP="$PWD/out/test"
"$JAVA" -Duser.home="$HOME_TEST" -javaagent:"$AGENT" -cp "$CP" AgentUi
"$JAVA" -Duser.home="$HOME_TEST" -javaagent:"$AGENT" -cp "$CP" AgentUiChild "$CP"
mkdir -p out/test-obf
javac --release 17 -cp "$AGENT" -d out/test-obf $(find test-obf -name '*.java') test/AgentUiObfuscated.java
echo '{"id": "1.21.1", "world_version": 3955}' > out/test-obf/version.json
: > "$HOME_TEST/.zerotelemetry/no-mapping-download" 2>/dev/null || { mkdir -p "$HOME_TEST/.zerotelemetry"; : > "$HOME_TEST/.zerotelemetry/no-mapping-download"; }
"$JAVA" -Duser.home="$HOME_TEST" -javaagent:"$AGENT" -cp out/test-obf AgentUiObfuscated
"$JAVA" -Duser.home="$HOME_TEST" -javaagent:"$AGENT" -cp "$CP" Scale
"$JAVA" -Duser.home="$HOME_TEST" -javaagent:"$AGENT" -cp "$CP" Main "$CP" out/badge-preview.png
"$JAVA" -Duser.home="$HOME_TEST" -javaagent:"$AGENT" -cp "$CP" Hidden "$CP"
"$JAVA" -Duser.home="$HOME_TEST" -javaagent:"$AGENT" -cp "$CP" Ui "$CP" out/ui-preview.png
"$JAVA" -cp "$AGENT:$CP" zt.Rules
"$JAVA" -cp "$AGENT:$CP" zt.Paths2
"$JAVA" -cp "$AGENT:$CP" zt.Proc
"$JAVA" -cp "$AGENT:$CP" zt.Prof
"$JAVA" -cp "$AGENT:$CP" zt.Up
"$JAVA" -cp "$AGENT:$CP" zt.Helper
"$JAVA" -cp "$AGENT:$CP" zt.AttachTest "$AGENT" "$CP"
"$JAVA" -Duser.home="$HOME_TEST" -cp "$AGENT:$CP" zt.InstallerUi
sh test/cross.sh
echo "All automated ZeroTelemetry checks passed. Real Minecraft testing is still required."
