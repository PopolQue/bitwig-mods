# Shared paths for the build scripts. Source it: . scripts/env.sh
# Override any value by exporting it before running a script.
ROOT=${ROOT:-$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)}
# The mod folder to build: the repo root, or e.g. dev/devtest (MOD_DIR=dev/devtest scripts/build.sh)
case "${MOD_DIR:-}" in ""|.) MOD_DIR="$ROOT" ;; /*) ;; *) MOD_DIR="$ROOT/$MOD_DIR" ;; esac
MOD_ID=$(python3 -I -c 'import json,sys; print(json.load(open(sys.argv[1]))["mod"]["id"])' "$MOD_DIR/mod.json")

JAVA_HOME=${JAVA_HOME_25:-$(/usr/libexec/java_home -v 25 2>/dev/null)}
JAVA="$JAVA_HOME/bin/java"; JAVAC="$JAVA_HOME/bin/javac"; JAR="$JAVA_HOME/bin/jar"; JAVAP="$JAVA_HOME/bin/javap"

# Bitwig 6.1.4 (reference build): installed as "Bitwig Studio 5.app" on this machine
BITWIG_APP=${BITWIG_APP:-"/Applications/Bitwig Studio 5.app"}
BITWIG_JAR="$BITWIG_APP/Contents/Java/bitwig.jar"
LIBS_JAR="$BITWIG_APP/Contents/Java/libs.jar"
BITWIG_SHA256=5c2b1895bbb9e7d08d9216de421985bb1f24b2ee62762c9451b4fe847df2469f

# Patchbay install (override by exporting PATCHBAY=/path/to/Patchbay-1.0.0-macos)
if [ -z "${PATCHBAY:-}" ]; then
  if [ -n "${BML:-}" ]; then
    PATCHBAY="$BML"
  else
    PATCHBAY=$(ls -d \
      "$HOME/Library/Application Support/PatchbayLauncher/installs"/Patchbay-*-macos \
      "$HOME/Applications"/Patchbay-*-macos \
      "$HOME/Downloads"/Patchbay-*-macos \
      "$HOME/Library/Application Support/PatchbayLauncher/installs"/BML-*-macos \
      2>/dev/null | sort | tail -n 1 || true)
  fi
fi
BML="$PATCHBAY"
KIT="$PATCHBAY/modkit"
if [ -f "$KIT/patchbay-modkit.jar" ]; then
  MODKIT_JAR="$KIT/patchbay-modkit.jar"
  API_JAR="$KIT/patchbay-api.jar"
else
  MODKIT_JAR="$KIT/bml-modkit.jar"
  API_JAR="$KIT/bml-api.jar"
fi
JARSEARCH="$BML/docs/sdk/jarsearch.py"

BUILD="$ROOT/build"
COMPILE_JAR="$BUILD/bitwig614-compile.jar"
OUT="$ROOT/out/$MOD_ID"
