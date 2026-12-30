#!/bin/bash
# Unit test JVM untuk M-Ping (PingEngine, AutoStartPolicy, MeteorStyle,
# SettingsSelection) tanpa Android/emulator.
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="$HOME/workspace/tools/jdk17"
export PATH="$JAVA_HOME/bin:$PATH"
OUT="build/test"
rm -rf "$OUT"
mkdir -p "$OUT"
javac -encoding UTF-8 -d "$OUT" \
  app/src/main/java/com/fatkhur/mping/PingEngine.java \
  app/src/main/java/com/fatkhur/mping/AutoStartPolicy.java \
  app/src/main/java/com/fatkhur/mping/MeteorStyle.java \
  app/src/main/java/com/fatkhur/mping/SettingsSelection.java \
  tests/PingEngineTest.java \
  tests/AutoStartPolicyTest.java \
  tests/MeteorStyleTest.java \
  tests/SettingsSelectionTest.java
java -cp "$OUT" PingEngineTest
java -cp "$OUT" AutoStartPolicyTest
java -cp "$OUT" MeteorStyleTest
java -cp "$OUT" SettingsSelectionTest
