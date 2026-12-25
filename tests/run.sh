#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" app/src/main/java/com/drcjm/inkgo/Game.java app/src/main/java/com/drcjm/inkgo/Review.java tests/GameTest.java
java -cp "$out" com.drcjm.inkgo.GameTest
