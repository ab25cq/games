#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p build/engine-test
javac -d build/engine-test app/src/main/java/com/ab25cq/games/pipe/Game.java app/src/main/java/com/ab25cq/games/maze/Game.java app/src/main/java/com/ab25cq/games/pipe/CharacterTouch.java tests/PipeGameTest.java tests/MazeGameTest.java tests/CharacterTouchTest.java app/src/main/java/com/ab25cq/games/tank/Game.java tests/TankGameTest.java app/src/main/java/com/ab25cq/games/invaders/Game.java tests/InvadersGameTest.java app/src/main/java/com/ab25cq/games/blocks/Game.java tests/BlocksGameTest.java app/src/main/java/com/ab25cq/games/billing/DonationProduct.java tests/DonationProductTest.java app/src/main/java/com/ab25cq/games/input/PlayerTouch.java tests/PlayerTapFireTest.java
java -cp build/engine-test com.ab25cq.games.pipe.PipeGameTest
java -cp build/engine-test com.ab25cq.games.maze.MazeGameTest
java -cp build/engine-test com.ab25cq.games.pipe.CharacterTouchTest
java -cp build/engine-test com.ab25cq.games.tank.TankGameTest
java -cp build/engine-test com.ab25cq.games.invaders.InvadersGameTest
java -cp build/engine-test com.ab25cq.games.blocks.BlocksGameTest
java -cp build/engine-test com.ab25cq.games.billing.DonationProductTest
java -cp build/engine-test com.ab25cq.games.input.PlayerTapFireTest
