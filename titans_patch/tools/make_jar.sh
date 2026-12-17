#!/usr/bin/env bash
# Builds the patched classes and swaps them into a copy of the original Titans of the Wild jar.
# usage: tools/make_jar.sh [original.jar] [out.jar]
set -euo pipefail
cd "$(dirname "$0")/.."
IN=${1:-libs/titans_of_the_wild-0.22.20.jar}
OUT=${2:-../dist/titans_of_the_wild-0.22.21.jar}
./gradlew --no-daemon -q build
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
(cd "$WORK" && unzip -q -o "$OLDPWD/build/libs/titans_patch-0.22.21.jar" 'com/*')
unzip -p "$IN" META-INF/mods.toml | sed '0,/^version="0.22.9"/s//version="0.22.21"/' > "$WORK/mods.toml"
PAIRS=("META-INF/mods.toml=$WORK/mods.toml")
while IFS= read -r f; do PAIRS+=("$f=$WORK/$f"); done < <(cd "$WORK" && find com -name '*.class' | sort)
mkdir -p "$(dirname "$OUT")"
python3 tools/patch_jar.py "$IN" "$OUT" "${PAIRS[@]}"
