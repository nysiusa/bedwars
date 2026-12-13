#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

API_JAR="/home/whoami/Documents/bedwars/cache/patched_1.8.8.jar"
SERVER_PLUGINS="/home/whoami/Documents/bedwars/plugins"
BUILD_DIR="build"
CLASSES_DIR="$BUILD_DIR/classes"
OUT_JAR="dist/BedWars.jar"

if [ ! -f "$API_JAR" ]; then
  echo "ERROR: Paper 1.8.8 jar not found at $API_JAR"
  exit 1
fi

rm -rf "$BUILD_DIR"
mkdir -p "$CLASSES_DIR" dist "$SERVER_PLUGINS"

find src/main/java -name "*.java" > "$BUILD_DIR/sources.txt"

javac -encoding UTF-8 -source 1.8 -target 1.8 -cp "$API_JAR" -d "$CLASSES_DIR" @"$BUILD_DIR/sources.txt"
cp -r src/main/resources/* "$CLASSES_DIR/"

jar cf "$OUT_JAR" -C "$CLASSES_DIR" .
cp "$OUT_JAR" "$SERVER_PLUGINS/BedWars.jar"

echo "Built and installed: $SERVER_PLUGINS/BedWars.jar"
