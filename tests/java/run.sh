#!/usr/bin/env bash
# Runs the tests of the plain-Java mesh logic (android-native/) on a PC, no Android SDK needed.
# org.json (the same API Android has) is fetched once from github.com/stleary/JSON-java.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
WORK="${TMPDIR:-/tmp}/tirs-java-tests"
JSON="${JSON_JAVA_DIR:-$WORK/json-java}"
mkdir -p "$WORK"
if [ ! -d "$JSON/src/main/java/org/json" ]; then
  git clone -q --depth 1 https://github.com/stleary/JSON-java.git "$JSON"
fi
PURE="U Keys Net Env Store Chunks Sync Node UpdateFiles"
SRC=()
for c in $PURE; do SRC+=("$ROOT/android-native/$c.java"); done
rm -rf "$WORK/out" && mkdir -p "$WORK/out"
if ! javac -encoding UTF-8 -nowarn -d "$WORK/out" $(find "$JSON/src/main/java/org/json" -name '*.java') "${SRC[@]}" "$ROOT/tests/java/TirsTests.java" 2> "$WORK/javac.log"; then
  grep -v '^Note:' "$WORK/javac.log"
  exit 1
fi
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$WORK/out" com.luachsport.tirs.TirsTests
