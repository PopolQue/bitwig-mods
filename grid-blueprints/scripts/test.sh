#!/bin/sh
# Compiles the Bitwig-free sources (every class in src/ that imports no Bitwig or framework class) with the tests and runs them.
set -eu
. "$(dirname -- "$0")/env.sh"
OUTDIR="$BUILD/test-classes"
rm -rf "$OUTDIR"; mkdir -p "$OUTDIR"
PURE=$(find "$ROOT/src" -name '*.java' -exec grep -L -E '^import (bitwig\.|com\.bitwig\.|bml\.)' {} + </dev/null || true)
"$JAVAC" --release 21 -encoding UTF-8 -Xlint:all -d "$OUTDIR" $PURE $(find "$ROOT/test" -name '*.java')
"$JAVA" -ea -cp "$OUTDIR" patchbaymods.gridblueprints.TestRunner
