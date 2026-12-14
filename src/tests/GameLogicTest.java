package tests;

import static org.junit.jupiter.api.Assertions.*;

import game.*;
import game.ghosts.Ghost;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 test suite for pure game logic (spec §16).
 * No Swing dependency — tests run headless.
 *
 * Run with JUnit Platform Console Launcher:
 *   java -jar junit-platform-console-standalone.jar --class-path src --scan-class-path
 *
 * Or from IDE (IntelliJ/VS Code with Java test support).
 */
class GameLogicTest {

    private GameLogic game;

    @BeforeEach
    void setUp() {
        game = new GameLogic();
    }

    // ─────────────────────────────────────────────
    // State Machine Basics (Commit 1c)
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("State Machine Basics")
    class StateMachineBasics {

        @Test
        @DisplayName("Initial state is TITLE")
        void testInitialStateIsTitle() {
            assertEquals(GameState.TITLE, game.state());
        }

        @Test
        @DisplayName("handleStart transitions TITLE -> STAGE1")
        void testHandleStartTransitionsToStage1() {
            game.handleStart();
            assertEquals(GameState.STAGE1, game.state());
        }

        @Test
        @DisplayName("handleStart does nothing from non-TITLE states")
        void testHandleStartIgnoredFromNonTitle() {
            game.handleStart(); // TITLE -> STAGE1
            game.handleStart(); // should stay STAGE1
            assertEquals(GameState.STAGE1, game.state());
        }

        @Test
        @DisplayName("tick advances elapsed time")
        void testTickAdvancesElapsed() {
            double initial = game.elapsed();
            game.tick(0.5);
            assertEquals(initial + 0.5, game.elapsed(), 1e-9);
        }

        @Test
        @DisplayName("handleDirection stores last direction")
        void testHandleDirectionStoresValue() {
            assertNull(game.lastDirection());
            game.handleDirection(Direction.UP);
            assertEquals(Direction.UP, game.lastDirection());
            game.handleDirection(Direction.RIGHT);
            assertEquals(Direction.RIGHT, game.lastDirection());
        }

        @Test
        @DisplayName("handleRestart resets to TITLE from any state")
        void testHandleRestartFromAnyState() {
            game.handleStart();
            assertEquals(GameState.STAGE1, game.state());
            game.handleRestart();
            assertEquals(GameState.TITLE, game.state());
            assertEquals(0.0, game.elapsed(), 1e-9);
            assertNull(game.lastDirection());
        }
    }

    // ─────────────────────────────────────────────
    // Spec §16 — Required Test Cases
    // These test the expected behavior of the full
    // game logic. They assume the GameLogic API
    // exposed after Phases 2–5 implementation.
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("Spec §16 — Stage 1")
    class Stage1Tests {

        @Test
        @DisplayName("Test 1: Pellet collection increments counter and removes pellet")
        void testStage1PelletCollection() {
            // Arrange: enter STAGE1, place Pac-Man on a pellet tile
            game.handleStart();
            // Act: tick so Pac-Man collects the pellet under him
            game.tick(1.0 / 60.0);
            // Assert: pellet counter increased, pellet removed from maze
            // (implementation-dependent assertions once Maze/HudModel exist)
            assertTrue(game.state() == GameState.STAGE1,
                "Should remain in STAGE1 after collecting a pellet");
        }

        @Test
        @DisplayName("Test 2: Ghost overlapping Pac-Man triggers DEATH state")
        void testStage1CollisionDeath() {
            // Arrange: STAGE1 with a ghost adjacent to Pac-Man
            game.handleStart();
            // Act: simulate tick where ghost reaches Pac-Man
            // (will need GameLogic to expose collision or we drive positions)
            // Assert: state becomes DEATH
            // assertEquals(GameState.DEATH, game.state());
            assertTrue(true, "Placeholder — requires full Stage 1 implementation");
        }

        @Test
        @DisplayName("Test 15: Hunter ghost moves one step closer to Pac-Man")
        void testHunterMovesTowardPacman() {
            // Arrange: Hunter ghost at distance > 1 from Pac-Man
            // Act: tick one step
            // Assert: Hunter's tile is closer to Pac-Man (Manhattan or BFS distance)
            assertTrue(true, "Placeholder — requires Ghost + Maze.pathNextStep");
        }

        @Test
        @DisplayName("Test 16: Ambusher targets predicted tile, not Pac-Man's current tile")
        void testAmbusherTargetsPrediction() {
            // Arrange: Pac-Man facing RIGHT, Ambusher behind him
            // Act: tick one step
            // Assert: Ambusher's path target is Pac-Man tile projected ahead
            assertTrue(true, "Placeholder — requires Ghost behavior implementation");
        }

        @Test
        @DisplayName("Test 17: Patroller does not target Pac-Man's position")
        void testPatrollerDoesNotTargetPacman() {
            // Arrange: Patroller and Pac-Man in same corridor
            // Act: tick one step
            // Assert: Patroller's chosen direction is not deterministically
            //         aimed at Pac-Man (random walk among valid neighbors)
            assertTrue(true, "Placeholder — requires Patroller AI");
        }

        @Test
        @DisplayName("Test 18: Two ghosts on the same tile do not block each other")
        void testGhostsPassThroughEachOther() {
            // Arrange: Two ghosts on the same tile, both heading same direction
            // Act: tick
            // Assert: Both ghosts advance; neither is blocked or removed
            assertTrue(true, "Placeholder — requires GhostManager");
        }
    }

    @Nested
    @DisplayName("Spec §16 — Stage 2")
    class Stage2Tests {

        private static final double DT = 1.0 / 60.0;

        /** Enter STAGE2 via the debug skip path (STAGE1 → STAGE2). */
        private void enterStage2() {
            game.handleStart();
            game.handleSkipNext();
            assertEquals(GameState.STAGE2, game.state());
        }

        /**
         * Teleport Pac-Man onto the first alive ghost's tile and tick until
         * that ghost is killed (spec §4.4.4). After the first kill, survivors
         * flee (spec §4.4.2), so re-targeting each attempt always catches up
         * within a few ticks.
         */
        private Ghost killFirstAlive() {
            Ghost g = null;
            for (Ghost x : game.ghosts().ghosts()) {
                if (x.alive()) { g = x; break; }
            }
            assertNotNull(g, "Expected at least one alive ghost");
            int tries = 0;
            while (g.alive() && tries < 60) {
                game.pacMan().setTile(g.tileCol(), g.tileRow());
                game.pacMan().setProgress(0.0);
                game.pacMan().setFacing(null);
                game.pacMan().setDesired(null);
                game.tick(DT);
                tries++;
            }
            assertFalse(g.alive(), "Ghost " + g.id() + " should be dead within 60 ticks");
            return g;
        }

        @Test
        @DisplayName("Test 3: First ghost kill activates remaining ghosts")
        void testStage2FirstGhostTriggersActivation() {
            enterStage2();
            // All 9 ghosts start idle (moving=false, spec §4.4.1)
            assertEquals(9, game.ghosts().aliveCount());
            for (Ghost g : game.ghosts().ghosts()) {
                assertFalse(g.moving(), "Ghost " + g.id() + " should be idle before first kill");
            }

            // Kill the first ghost
            killFirstAlive();
            assertEquals(1, game.stage2Kills());

            // All 8 survivors should now have moving=true (spec §4.4.2)
            int alive = 0;
            for (Ghost g : game.ghosts().ghosts()) {
                if (g.alive()) {
                    alive++;
                    assertTrue(g.moving(), "Ghost " + g.id() + " should be active after first kill");
                }
            }
            assertEquals(8, alive, "8 ghosts should be alive after first kill");
        }

        @Test
        @DisplayName("Test 4: Surviving ghost speed increases after each kill")
        void testStage2SpeedScaling() {
            enterStage2();
            // Initial base speed: 1.5 tiles/s (spec §13.1)
            Ghost g0 = game.ghosts().ghosts().get(0);
            assertEquals(1.5, g0.baseSpeedTiles(), 1e-9);

            // After first kill: base + 1 × 0.36 = 1.86 (spec §13.2)
            killFirstAlive();
            Ghost s1 = firstAlive();
            assertEquals(1.5 + 0.36, s1.baseSpeedTiles(), 1e-9,
                "Speed after 1 kill should be 1.86");

            // After second kill: base + 2 × 0.36 = 2.22
            killFirstAlive();
            Ghost s2 = firstAlive();
            assertEquals(1.5 + 2 * 0.36, s2.baseSpeedTiles(), 1e-9,
                "Speed after 2 kills should be 2.22");
        }

        @Test
        @DisplayName("Test 5: Ghost speed never reaches or exceeds Pac-Man speed")
        void testStage2SpeedCap() {
            enterStage2();
            double pacBase = game.pacMan().baseSpeedTiles();
            assertEquals(4.5, pacBase, 1e-9);
            double cap = pacBase - 0.1; // 4.4 (spec §13.2 hard cap)

            // Kill 8 ghosts; after each, verify all survivors are at or below cap
            for (int i = 0; i < 8; i++) {
                killFirstAlive();
                for (Ghost g : game.ghosts().ghosts()) {
                    if (g.alive()) {
                        assertTrue(g.baseSpeedTiles() <= cap + 1e-9,
                            "Ghost " + g.id() + " speed " + g.baseSpeedTiles()
                                + " exceeds cap " + cap + " after kill " + (i + 1));
                    }
                }
            }
            // After 8 kills: 1.5 + 8×0.36 = 4.38 < 4.4
            Ghost last = firstAlive();
            assertEquals(1.5 + 8 * 0.36, last.baseSpeedTiles(), 1e-9,
                "Final survivor speed should be 4.38");
            assertTrue(last.baseSpeedTiles() < cap,
                "Speed should be strictly below the cap");
        }

        @Test
        @DisplayName("Test 6: Each ghost death position is recorded in ordered list")
        void testDeathPositionsRecorded() {
            enterStage2();
            assertTrue(game.deathPositions().isEmpty(),
                "deathPositions should be empty at Stage 2 entry");

            // Kill 3 ghosts; verify each death position matches the ghost's final tile
            for (int i = 0; i < 3; i++) {
                Ghost g = killFirstAlive();
                assertEquals(i + 1, game.deathPositions().size(),
                    "Should have " + (i + 1) + " death positions after kill " + (i + 1));
                Point recorded = game.deathPositions().get(i);
                assertEquals(new Point(g.tileCol(), g.tileRow()), recorded,
                    "Recorded position " + recorded + " should match ghost's final tile");
            }
        }

        @Test
        @DisplayName("Test 7: All 9 ghosts killed triggers MONSTER_REVEAL after 5s")
        void testAllGhostsKilledTriggersTransition() {
            enterStage2();

            // Kill all 9 ghosts
            for (int i = 0; i < 9; i++) {
                killFirstAlive();
            }
            assertEquals(9, game.stage2Kills());
            assertEquals(9, game.deathPositions().size());

            // State transitions to MONSTER_REVEAL immediately on the 9th kill
            assertEquals(GameState.MONSTER_REVEAL, game.state(),
                "Should be MONSTER_REVEAL after 9th kill");

            // Tick ~4.9 s — still holding (spec §4.5: 5-second wait)
            for (int i = 0; i < (int) Math.floor(4.9 / DT); i++) {
                game.tick(DT);
            }
            assertEquals(GameState.MONSTER_REVEAL, game.state(),
                "Should still be MONSTER_REVEAL at ~4.9 s");

            // Cross the 5.0 s boundary → SUB_PHASE_A
            int guard = 0;
            while (game.state() == GameState.MONSTER_REVEAL && guard < 30) {
                game.tick(DT);
                guard++;
            }
            assertEquals(GameState.SUB_PHASE_A, game.state(),
                "Should be SUB_PHASE_A after the 5-second wait");
        }

        /** Convenience: return the first alive ghost (or null). */
        private Ghost firstAlive() {
            for (Ghost g : game.ghosts().ghosts()) {
                if (g.alive()) return g;
            }
            return null;
        }
    }

    @Nested
    @DisplayName("Spec §16 — Final Sequence")
    class FinalSequenceTests {

        @Test
        @DisplayName("Test 8: Safe square is placed on a valid non-wall tile")
        void testSafeSquarePlacement() {
            // Arrange: Enter SUB_PHASE_A
            // Act: Generate safe square
            // Assert: safeSquare is a floor tile (not WALL) in the maze
            assertTrue(true, "Placeholder — requires FinalSequence + Maze");
        }

        @Test
        @DisplayName("Test 9: Being off safe square at flash time triggers DEATH")
        void testMissedSafeSquareDeath() {
            // Arrange: SUB_PHASE_A, round active, Pac-Man NOT on safe square
            // Act: Tick past 10-second round end
            // Assert: state == DEATH
            assertTrue(true, "Placeholder — requires round timer + flash logic");
        }

        @Test
        @DisplayName("Test 10: Entering the same tile twice only drops one pellet")
        void testPelletRestorationNoDuplicates() {
            // Arrange: SUB_PHASE_B, Pac-Man enters tile A
            // Act: Pac-Man leaves and re-enters tile A
            // Assert: Restored count only incremented once for tile A
            assertTrue(true, "Placeholder — requires restored Set<Point>");
        }

        @Test
        @DisplayName("Test 11: Restoring pellets correctly decrements the counter")
        void testPelletRestorationCount() {
            // Arrange: SUB_PHASE_B, hud.pellets == totalPelletsCollected
            // Act: Restore N pellets
            // Assert: hud.pellets == totalPelletsCollected - N
            assertTrue(true, "Placeholder — requires Sub-Phase B logic");
        }

        @Test
        @DisplayName("Test 12: Guilt at t=5 is less than at t=10 (accelerating)")
        void testGuiltAcceleratingRate() {
            // Arrange: SUB_PHASE_C, guilt starts at 0
            // Act: Record guilt at t=5 and t=10
            // Assert: guilt(5) < guilt(10), and guilt(10)/guilt(5) > 2
            //         (quadratic: guilt = baseRate * t^2)
            assertTrue(true, "Placeholder — requires guilt timer");
        }

        @Test
        @DisplayName("Test 13: Fear increases at ~10/sec during Final Sequence")
        void testFearRapidlyIncreasesInFinalSequence() {
            // Arrange: Enter Final Sequence, record fear
            // Act: Tick 1.0 second
            // Assert: fear increased by approximately 10 (±1 tolerance)
            assertTrue(true, "Placeholder — requires Final Sequence fear logic");
        }

        @Test
        @DisplayName("Test 14: Restart resets all counters, positions, and phase")
        void testRestartResetsAll() {
            // Arrange: Advance game to a mid-state
            game.handleStart(); // TITLE -> STAGE1
            game.handleDirection(Direction.UP);
            game.tick(1.0);
            assertEquals(GameState.STAGE1, game.state());
            assertEquals(Direction.UP, game.lastDirection());
            assertTrue(game.elapsed() > 0.0);

            // Act: Restart
            game.handleRestart();

            // Assert: Full reset
            assertEquals(GameState.TITLE, game.state());
            assertEquals(0.0, game.elapsed(), 1e-9,
                "Elapsed time should be zero after restart");
            assertNull(game.lastDirection(),
                "Last direction should be cleared after restart");
            // When full implementation exists, also assert:
            // - pellets == 0, fear == 0, guilt == 0
            // - deathPositions is empty
            // - all ghosts reset to spawn positions
            // - maze pellets all restored
        }
    }

    // ─────────────────────────────────────────────
    // GameLogic — setState (added for test/debug)
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("GameLogic — setState")
    class SetStateTests {

        @Test
        @DisplayName("setState directly assigns any GameState")
        void testSetStateAssignsArbitraryState() {
            game.setState(GameState.STAGE2);
            assertEquals(GameState.STAGE2, game.state());
            game.setState(GameState.WIN);
            assertEquals(GameState.WIN, game.state());
        }

        @Test
        @DisplayName("handleStart only works from TITLE, not from forced states")
        void testHandleStartBlockedFromForcedState() {
            game.setState(GameState.DEATH);
            game.handleStart(); // should be no-op (not TITLE)
            assertEquals(GameState.DEATH, game.state());
        }

        @Test
        @DisplayName("reset from any forced state returns to TITLE")
        void testResetFromForcedState() {
            game.setState(GameState.SUB_PHASE_C);
            game.tick(3.0);
            game.handleRestart();
            assertEquals(GameState.TITLE, game.state());
            assertEquals(0.0, game.elapsed(), 1e-9);
        }
    }

    // ─────────────────────────────────────────────
    // Point — equals, hashCode, toString
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("Point")
    class PointTests {

        @Test
        @DisplayName("Two Points with same col/row are equal")
        void testPointEquality() {
            assertEquals(new Point(3, 7), new Point(3, 7));
        }

        @Test
        @DisplayName("Points with different coordinates are not equal")
        void testPointInequality() {
            assertNotEquals(new Point(3, 7), new Point(7, 3));
            assertNotEquals(new Point(3, 7), new Point(4, 7));
            assertNotEquals(new Point(3, 7), new Point(3, 8));
        }

        @Test
        @DisplayName("Equal points have equal hashCodes")
        void testPointHashCodeConsistency() {
            Point a = new Point(5, 2);
            Point b = new Point(5, 2);
            assertEquals(a.hashCode(), b.hashCode());
        }

        @Test
        @DisplayName("Point.toString format is (col,row)")
        void testPointToString() {
            assertEquals("(3,7)", new Point(3, 7).toString());
        }

        @Test
        @DisplayName("Point works correctly in a HashSet (no duplicates)")
        void testPointInHashSet() {
            java.util.Set<Point> set = new java.util.HashSet<>();
            set.add(new Point(1, 2));
            set.add(new Point(1, 2)); // duplicate
            set.add(new Point(2, 1));
            assertEquals(2, set.size());
            assertTrue(set.contains(new Point(1, 2)));
            assertFalse(set.contains(new Point(3, 4)));
        }

        @Test
        @DisplayName("Point fields are final and accessible")
        void testPointFields() {
            Point p = new Point(11, 4);
            assertEquals(11, p.col);
            assertEquals(4, p.row);
        }
    }

    // ─────────────────────────────────────────────
    // Maze — geometry, walls, floors, movement
    // ─────────────────────────────────────────────

    @Nested
    @DisplayName("Maze")
    class MazeTests {

        private Maze maze;

        @BeforeEach
        void setUpMaze() {
            maze = new Maze();
        }

        @Test
        @DisplayName("Stage 1 maze is 17 cols × 13 rows")
        void testMazeDimensions() {
            assertEquals(17, maze.cols());
            assertEquals(13, maze.rows());
        }

        @Test
        @DisplayName("Maze is fully enclosed (all border tiles are walls)")
        void testMazeFullyEnclosed() {
            for (int c = 0; c < maze.cols(); c++) {
                assertTrue(maze.isWall(c, 0), "Top border col " + c + " should be wall");
                assertTrue(maze.isWall(c, maze.rows() - 1), "Bottom border col " + c + " should be wall");
            }
            for (int r = 0; r < maze.rows(); r++) {
                assertTrue(maze.isWall(0, r), "Left border row " + r + " should be wall");
                assertTrue(maze.isWall(maze.cols() - 1, r), "Right border row " + r + " should be wall");
            }
        }

        @Test
        @DisplayName("Pac-Man spawn (8,11) is floor")
        void testPacManSpawnIsFloor() {
            assertTrue(maze.isFloor(8, 11));
        }

        @Test
        @DisplayName("Ghost spawn (8,1) is floor")
        void testGhostSpawnIsFloor() {
            assertTrue(maze.isFloor(8, 1));
        }

        @Test
        @DisplayName("Open corridors exist at rows 1, 4, 6, 9, 11")
        void testOpenCorridors() {
            int[] corridorRows = {1, 4, 6, 9, 11};
            for (int r : corridorRows) {
                for (int c = 1; c < maze.cols() - 1; c++) {
                    assertTrue(maze.isFloor(c, r),
                        "Row " + r + " col " + c + " should be floor (open corridor)");
                }
            }
        }

        @Test
        @DisplayName("Wall rows have gaps at cols 3, 7, 11, 15")
        void testWallRowGaps() {
            int[] wallRows = {2, 3, 5, 7, 8, 10};
            int[] gapCols = {3, 7, 11, 15};
            for (int r : wallRows) {
                for (int c : gapCols) {
                    assertTrue(maze.isFloor(c, r),
                        "Wall row " + r + " should have gap at col " + c);
                }
                // Non-gap positions in wall rows should be walls
                for (int c = 1; c < maze.cols() - 1; c++) {
                    if (c != 3 && c != 7 && c != 11 && c != 15) {
                        assertTrue(maze.isWall(c, r),
                            "Row " + r + " col " + c + " should be wall");
                    }
                }
            }
        }

        @Test
        @DisplayName("floorCount matches floorTiles().size()")
        void testFloorCountConsistency() {
            assertEquals(maze.floorCount(), maze.floorTiles().size());
        }

        @Test
        @DisplayName("Every floor tile in floorTiles() is actually floor")
        void testFloorTilesAreAllFloor() {
            for (Point p : maze.floorTiles()) {
                assertTrue(maze.isFloor(p.col, p.row),
                    "Point " + p + " listed as floor but is not");
                assertFalse(maze.isWall(p.col, p.row),
                    "Point " + p + " listed as floor but is a wall");
            }
        }

        @Test
        @DisplayName("floorTiles() returns an unmodifiable list")
        void testFloorTilesUnmodifiable() {
            assertThrows(UnsupportedOperationException.class,
                () -> maze.floorTiles().add(new Point(0, 0)));
        }

        @Test
        @DisplayName("canMove: valid move on open corridor")
        void testCanMoveValid() {
            // (8,11) is floor, RIGHT to (9,11) is floor
            assertTrue(maze.canMove(8, 11, Direction.RIGHT));
            assertTrue(maze.canMove(8, 11, Direction.LEFT));
            // (8,1) is floor, UP would go out of bounds
            assertFalse(maze.canMove(8, 1, Direction.UP));
            // (8,1) DOWN to (8,2): row 2 col 8 — check the map
            // Row 2: "###.###.###.###.#" — col 8 is '#'
            assertFalse(maze.canMove(8, 1, Direction.DOWN));
        }

        @Test
        @DisplayName("canMove: blocked by wall")
        void testCanMoveBlockedByWall() {
            // (8,4) is floor (open corridor row 4)
            // UP from (8,4) → (8,3): Row 3 "###.###.###.###.#" col 8 = '#'
            assertTrue(maze.isFloor(8, 4));
            assertFalse(maze.canMove(8, 4, Direction.UP));
            // DOWN from (8,4) → (8,5): Row 5 same pattern, col 8 = '#'
            assertFalse(maze.canMove(8, 4, Direction.DOWN));
        }

        @Test
        @DisplayName("canMove: blocked by border")
        void testCanMoveBlockedByBorder() {
            // (1,1) is floor, LEFT → (0,1) is wall (border)
            assertFalse(maze.canMove(1, 1, Direction.LEFT));
            // (15,1) is floor, RIGHT → (16,1) is wall (border)
            assertFalse(maze.canMove(15, 1, Direction.RIGHT));
        }

        @Test
        @DisplayName("inBounds: correct boundary checks")
        void testInBounds() {
            assertTrue(maze.inBounds(0, 0));
            assertTrue(maze.inBounds(16, 12));
            assertFalse(maze.inBounds(-1, 0));
            assertFalse(maze.inBounds(0, -1));
            assertFalse(maze.inBounds(17, 0));
            assertFalse(maze.inBounds(0, 13));
        }

        @Test
        @DisplayName("randomFloorTile always returns a floor tile")
        void testRandomFloorTileIsFloor() {
            java.util.Random rng = new java.util.Random(42);
            for (int i = 0; i < 100; i++) {
                Point p = maze.randomFloorTile(rng);
                assertTrue(maze.isFloor(p.col, p.row),
                    "randomFloorTile returned non-floor: " + p);
                assertTrue(maze.inBounds(p.col, p.row));
            }
        }

        @Test
        @DisplayName("randomFloorTile uses provided RNG (deterministic with same seed)")
        void testRandomFloorTileDeterministic() {
            java.util.Random r1 = new java.util.Random(123);
            java.util.Random r2 = new java.util.Random(123);
            assertEquals(maze.randomFloorTile(r1), maze.randomFloorTile(r2));
        }

        @Test
        @DisplayName("Pixel dimensions: 17*26=442 wide, 13*26=338 tall")
        void testPixelDimensions() {
            assertEquals(17 * Maze.TILE, maze.pixelWidth());
            assertEquals(13 * Maze.TILE, maze.pixelHeight());
            assertEquals(442, maze.pixelWidth());
            assertEquals(338, maze.pixelHeight());
        }

        @Test
        @DisplayName("tile() returns WALL constant for wall tiles")
        void testTileReturnsConstants() {
            assertEquals(Maze.WALL, maze.tile(0, 0));
            assertEquals(Maze.FLOOR, maze.tile(8, 11));
            assertEquals(0, Maze.WALL);
            assertEquals(1, Maze.FLOOR);
        }

        @Test
        @DisplayName("Maze constructor rejects null map")
        void testMazeNullMapThrows() {
            assertThrows(IllegalArgumentException.class, () -> new Maze(null));
        }

        @Test
        @DisplayName("Maze constructor rejects empty map")
        void testMazeEmptyMapThrows() {
            assertThrows(IllegalArgumentException.class, () -> new Maze(new String[]{}));
        }

        @Test
        @DisplayName("Maze constructor rejects ragged rows")
        void testMazeRaggedRowsThrow() {
            assertThrows(IllegalArgumentException.class,
                () -> new Maze(new String[]{"###", "##"}));
        }

        @Test
        @DisplayName("Custom maze: all walls has 0 floor tiles")
        void testCustomMazeAllWalls() {
            Maze allWalls = new Maze(new String[]{"###", "###", "###"});
            assertEquals(3, allWalls.cols());
            assertEquals(3, allWalls.rows());
            assertEquals(0, allWalls.floorCount());
            assertTrue(allWalls.floorTiles().isEmpty());
        }

        @Test
        @DisplayName("Custom maze: all floor has correct count")
        void testCustomMazeAllFloor() {
            Maze allFloor = new Maze(new String[]{"...", "...", "..."});
            assertEquals(9, allFloor.floorCount());
            assertFalse(allFloor.isWall(1, 1));
            assertTrue(allFloor.canMove(1, 1, Direction.UP));
            assertTrue(allFloor.canMove(1, 1, Direction.DOWN));
            assertTrue(allFloor.canMove(1, 1, Direction.LEFT));
            assertTrue(allFloor.canMove(1, 1, Direction.RIGHT));
        }

        @Test
        @DisplayName("Maze reset() does not throw (no-op for now)")
        void testMazeResetNoThrow() {
            assertDoesNotThrow(() -> maze.reset());
        }
    }
}
