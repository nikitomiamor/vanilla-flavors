#!/usr/bin/env bash
# Builds the mod without Gradle: Minecraft 26.x is not obfuscated, so plain javac
# against the game jar and the libraries Modrinth already installed is enough.
# Usage (Linux, or Git Bash on Windows):  ./build.sh
# Override JAVA_HOME, MC_JAR, LIBS or MODS if something is somewhere else.
set -euo pipefail
cd "$(dirname "$0")"

VERSION=$(grep '^mod_version=' gradle.properties | cut -d= -f2)
MC=$(grep '^minecraft_version=' gradle.properties | cut -d= -f2)

if command -v cygpath >/dev/null; then
  SEP=';'
  native() { cygpath -w "$1"; }
  DATA="$APPDATA/ModrinthApp"
  JDK="${JAVA_HOME:-/c/Program Files/Eclipse Adoptium/jdk-25.0.4.101-hotspot}"
  JAVAC="$JDK/bin/javac"; JAR_TOOL="$JDK/bin/jar"
else
  SEP=':'
  native() { printf '%s' "$1"; }
  DATA="${XDG_DATA_HOME:-$HOME/.local/share}/ModrinthApp"
  FLATPAK="$HOME/.var/app/com.modrinth.ModrinthApp/data/ModrinthApp"
  if [ ! -d "$DATA" ] && [ -d "$FLATPAK" ]; then DATA="$FLATPAK"; fi
  JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"; JAR_TOOL="${JAVA_HOME:+$JAVA_HOME/bin/}jar"
fi

die() { echo "ERROR: $1" >&2; exit 1; }
shopt -s nullglob

# newest installed Fabric version of this Minecraft (hotfixes included)
if [ -z "${MC_JAR:-}" ]; then
  MC_JAR=$(printf '%s\n' "$DATA/meta/versions/$MC"[-.]*/*.jar | sort -V | tail -1)
fi
[ -f "$MC_JAR" ] || die "no Minecraft $MC jar in $DATA/meta/versions (open the $MC Fabric profile once in Modrinth, or set MC_JAR)"
LIBS="${LIBS:-$DATA/meta/libraries}"
[ -d "$LIBS" ] || die "no libraries in $LIBS (set LIBS)"

# Mod Menu and Cloth Config only to compile the config screen (they are not bundled)
if [ -z "${MODS:-}" ]; then
  for dir in "$DATA"/profiles/*"$MC"*/mods; do
    menu=("$dir"/modmenu-*.jar); cloth=("$dir"/cloth-config-*.jar)
    if [ ${#menu[@]} -gt 0 ] && [ ${#cloth[@]} -gt 0 ]; then MODS="$dir"; break; fi
  done
fi
[ -n "${MODS:-}" ] || die "no $MC profile with Mod Menu and Cloth Config in $DATA/profiles (set MODS to its mods folder)"
MOD_JARS=("$MODS"/modmenu-*.jar "$MODS"/cloth-config-*.jar)
[ ${#MOD_JARS[@]} -ge 2 ] || die "Mod Menu or Cloth Config missing in $MODS"

rm -rf build/classes build/res build/libs
mkdir -p build/classes build/res build/libs

# classpath: game + libraries (newest versions first)
CP="$(native "$MC_JAR")"
while IFS= read -r jar; do CP="$CP$SEP$(native "$jar")"; done < <(find "$LIBS" -name '*.jar' | sort -r)
for jar in "${MOD_JARS[@]}"; do CP="$CP$SEP$(native "$jar")"; done

find src/main/java -name '*.java' > build/sources.txt
"$JAVAC" --release 25 -encoding UTF-8 -proc:none -nowarn \
  -cp "$CP" -d build/classes @build/sources.txt

cp -r src/main/resources/. build/res/
sed -i "s/\${version}/$VERSION/" build/res/fabric.mod.json

JAR="build/libs/vanilla-flavors-$VERSION.jar"
"$JAR_TOOL" --create --file "$JAR" -C build/classes . -C build/res .
echo "OK -> $JAR"
