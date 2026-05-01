#!/bin/bash
# ─────────────────────────────────────────────────────────────
#  build.sh — Compile and optionally run the KSP system
#  Usage:
#    ./build.sh           → compile only
#    ./build.sh run       → compile + run (NSFNET, k=3)
#    ./build.sh run -k 5  → compile + run with k=5
# ─────────────────────────────────────────────────────────────

set -e
SRC_DIR="src/main/java"
OUT_DIR="out"
JAR_NAME="ksp.jar"
MAIN_CLASS="ksp.main.Main"

echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "  KSP System — Build Script"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"

# 1. Create output directory
mkdir -p "$OUT_DIR"

# 2. Collect all Java sources
find "$SRC_DIR" -name "*.java" > sources.txt
echo "[1/3] Found $(wc -l < sources.txt) Java source files"

# 3. Compile
echo "[2/3] Compiling..."
javac -d "$OUT_DIR" @sources.txt
echo "      Compilation successful ✓"

# 4. Package JAR
echo "[3/3] Packaging JAR: $JAR_NAME"
jar cfe "$JAR_NAME" "$MAIN_CLASS" -C "$OUT_DIR" .
echo "      JAR created ✓"
echo ""

# 5. Run if requested
if [ "$1" = "run" ]; then
    shift
    echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
    echo "  Running KSP System..."
    echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
    java -jar "$JAR_NAME" "$@"
fi

echo ""
echo "Usage examples:"
echo "  java -jar $JAR_NAME                        # NSFNET, k=3"
echo "  java -jar $JAR_NAME -k 5                   # k=5 paths"
echo "  java -jar $JAR_NAME -f sample_network.txt  # custom graph"
echo "  java -jar $JAR_NAME -k 4 -o myreport.txt"
