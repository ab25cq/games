#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/engine-test
javac -d build/engine-test app/src/main/java/com/ab25cq/pacmaze/Game.java tests/GameTest.java
java -cp build/engine-test com.ab25cq.pacmaze.GameTest
