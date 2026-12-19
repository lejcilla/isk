#!/bin/bash
# build classes + patch + jar, then simulate and render previews
set -e
S=/tmp/claude-0/s/862035722979/scratchpad
F=$S/forge/libraries; CP=$(find $F -name "*.jar" | grep -v installer | tr '\n' ':')
ORIG=/root/.claude/uploads/42b16eb2-9395-5095-af7c-71b697248e0c/8ae48340-titans_of_the_wild-0.22.24.jar
cd $S/mod
rm -rf classes && mkdir classes
javac -nowarn --release 17 -cp "$ORIG:$CP" -d classes $(find src -name "*.java") 2>&1 | grep -v "^Picked" || true
java -cp pbin:$S/asm.jar:$S/asm-tree.jar Patch $S/jar patched 2>&1 | grep -v "^Picked" | tail -1
python3 -I $S/tools/build_jar.py $S/out/titans_of_the_wild-0.23.0.jar
javac -nowarn --release 17 -cp "$S/out/titans_of_the_wild-0.23.0.jar:$CP" -d simbin sim/com/bloodwyrm/caraxes/client/anim/Sim.java 2>&1 | grep -v "^Picked" || true
