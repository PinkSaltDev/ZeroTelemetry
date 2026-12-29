#!/bin/sh
set -eu
cd "$(dirname "$0")"
rm -rf out
mkdir -p out/classes out/package
javac --release 8 -cp lib/asm-relocated.jar -d out/classes src/zt/*.java
cp -R out/classes/. out/package/
if [ -d resources ]; then cp -R resources/. out/package/; fi
(cd out/package && jar xf ../../lib/asm-relocated.jar)
cat > out/MANIFEST.MF <<'MANIFEST'
Manifest-Version: 1.0
Premain-Class: zt.Agent
Agent-Class: zt.Agent
Main-Class: zt.Installer
Can-Retransform-Classes: true
MANIFEST
jar cfm out/ZeroTelemetry.jar out/MANIFEST.MF -C out/package .
echo "Built out/ZeroTelemetry.jar"
