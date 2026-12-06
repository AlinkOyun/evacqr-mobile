#!/usr/bin/env bash
# Автономный прогон ядра без Gradle. Нужны JDK 17+ и kotlinc (KOTLINC=/путь/к/kotlinc).
set -euo pipefail
cd "$(dirname "$0")/.."
KOTLINC="${KOTLINC:-kotlinc}"
OUT="$(mktemp -d)"
"$KOTLINC" -nowarn -d "$OUT/core.jar" $(find core/src/main -name '*.kt') tools/ConformanceRunner.kt
STDLIB="$(dirname "$(readlink -f "$(command -v "$KOTLINC")")")/../lib/kotlin-stdlib.jar"
java -cp "$OUT/core.jar:$STDLIB" ConformanceRunnerKt spec/examples
