#!/usr/bin/env bash
# Builds the patched classes and swaps them into a copy of the original Titans of the Wild jar.
# usage: tools/make_jar.sh [original.jar] [out.jar]
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT=$PWD
IN=${1:-libs/titans_of_the_wild-0.22.22.jar}
OUT=${2:-../dist/titans_of_the_wild-0.22.23.jar}
./gradlew --no-daemon -q build
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
(cd "$WORK" && unzip -q -o "$ROOT/build/libs/titans_patch-0.22.23.jar" 'com/*')
unzip -p "$IN" META-INF/mods.toml | sed '0,/^version="[^"]*"/s//version="0.22.23"/' > "$WORK/mods.toml"
python3 tools/merge_anim.py "$IN" "$WORK/caraxes_original.animation.json" anim/roar.animation.json
PAIRS=("META-INF/mods.toml=$WORK/mods.toml" "assets/caraxes/animations/caraxes_original.animation.json=$WORK/caraxes_original.animation.json")
while IFS= read -r f; do PAIRS+=("$f=$WORK/$f"); done < <(cd "$WORK" && find com -name '*.class' | sort)
mkdir -p "$(dirname "$OUT")"
python3 tools/patch_jar.py "$IN" "$OUT" "${PAIRS[@]}"
