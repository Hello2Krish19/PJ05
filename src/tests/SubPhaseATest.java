import game.FinalSequence;
import game.GameLogic;
import game.GameState;
import game.Maze;
import game.Point;

import java.util.Random;

/**
 * Headless verification of commit 5b (spec §5.2, §14.3, §16 tests 8/9):
 *
 * Sub-Phase A — safe-square survival, 3 × 10 s rounds.
 *
 *   - Entering SUB_PHASE_A (via the full Stage 2 pipeline or the debug
 *     skip route) starts round 1 with a random safe square at a maze
 *     corner and the objective "Reach the safe square before the flash."
 *   - A new random safe square is generated each round (spec §18);
 *     user-directed change: the square is always one of the four
 *     floor corners (1,1), (15,1), (1,11), (15,11).
 *   - At each 10 s round expiry the flash fires: Pac-Man ON the safe
 *     tile survives (white flash ~1 s spares the tile); OFF it → DEATH
 *     (spec §16 test 9).
 *   - Surviving all three rounds → SUB_PHASE_B (commit 5c placeholder).
 *   - Fear rises at a constant 10/s during the Final Sequence
 *     (spec §14.3).
 *   - Pac-Man retains full control during Sub-Phase A.
 *
 * Plus unit-level checks of {@link FinalSequence} with a seeded RNG
 * (spec §16 test 8: safe square always on a valid, non-wall tile).
 */
public class SubPhaseATest {

    private static final double DT = 1.0 / 60.0;

    private static int passed = 0;
    private static int failed = 0;

    static void check(String label, boolean cond) {
        if (cond) {
            passed++;
            System.out.println("  PASS  " + label);
        } else {
            failed++;
            System.out.println("  FAIL  " + label);
        }
    }

    // ── Entry helpers (same pattern as Stage2Test) ──────────────────────

    /** Enter Stage 2 the legitimate way: collect the final pellet. */
    static void enterStage2(GameLogic gl) {
        gl.hud().pellets = 98; // 98 already collected...
        for (int r = 0; r < gl.maze().rows(); r++) {
            for (int c = 0; c < gl.maze().cols(); c++) {
                if (gl.maze().hasPellet(c, r) && !(c == 8 && r == 11)) {
                    gl.maze().removePellet(c, r);
                }
            }
        }
        gl.tick(0.016); // ...collect the last one at spawn → STAGE2
    }

    /** Teleport Pac-Man onto the first alive ghost and tick until killed. */
    static void killNextGhost(GameLogic gl) {
        game.ghosts.Ghost g = null;
        for (game.ghosts.Ghost x : gl.ghosts().ghosts()) {
            if (x.alive()) { g = x; break; }
        }
        if (g == null) return;
        int tries = 0;
        while (g.alive() && tries < 60) {
            gl.pacMan().setTile(g.tileCol(), g.tileRow());
            gl.pacMan().setProgress(0.0);
            gl.pacMan().setFacing(null);
            gl.pacMan().setDesired(null);
            gl.tick(DT);
            tries++;
        }
    }

    /**
     * Full legitimate pipeline: Stage 1 last pellet → Stage 2 → 9 kills
     * → MONSTER_REVEAL → 5 s hold → SUB_PHASE_A.
     */
    static GameLogic enterSubPhaseA() {
        GameLogic gl = new GameLogic();
        gl.handleStart();
        enterStage2(gl);
        for (int i = 0; i < 9; i++) killNextGhost(gl);
        check("MONSTER_REVEAL after 9th kill", gl.state() == GameState.MONSTER_REVEAL);
        gl.tick(5.1); // 5 s hold
        check("SUB_PHASE_A after 5 s hold", gl.state() == GameState.SUB_PHASE_A);
        return gl;
    }

    /** Teleport Pac-Man onto a given tile, stopped. */
    static void teleportPac(GameLogic gl, int col, int row) {
        gl.pacMan().setTile(col, row);
        gl.pacMan().setProgress(0.0);
        gl.pacMan().setFacing(null);
        gl.pacMan().setDesired(null);
    }

    /** True when p is one of the four floor corners of the maze. */
    static boolean isMazeCorner(Maze m, Point p) {
        return m.isFloor(p.col, p.row)
                && (p.row == 1 || p.row == m.rows() - 2)
                && (p.col == 1 || p.col == m.cols() - 2);
    }

    /**
     * A known floor tile that is never a safe square: the safe square is
     * always a maze corner, so mid-corridor tile (8,6) is guaranteed off.
     */
    static Point offSafeFloorTile(FinalSequence fs) {
        Point p = new Point(8, 6);
        return fs.isOnSafeSquare(p.col, p.row) ? new Point(8, 4) : p;
    }

    // ── Tests ────────────────────────────────────────────────────────────

    public static void main(String[] args) {
        testFullPipelineEntry();
        testDeathWhenOffSafeSquare();
        testSurviveOneRoundAdvancesWithNewSquare();
        testThreeRoundsThenSubPhaseB();
        testFearRises10PerSecond();
        testPacRetainsControl();
        testDebugSkipRouteEntersSubPhaseA();
        testUnitSafeSquareAlwaysCorner();
        testUnitRoundFlashCycle();
        testUnitThreeRoundsAllDone();
        System.out.println();
        System.out.println("=== Results: " + passed + " passed, " + failed + " failed ===");
    }

    /**
     * Entering Sub-Phase A the legitimate way: round 1 starts, safe square
     * is a floor tile, Pac-Man parked at spawn, objective text set, fear 0
     * (9 kills drained it to exactly 0, spec §14.2).
     */
    static void testFullPipelineEntry() {
        System.out.println("--- testFullPipelineEntry ---");
        GameLogic gl = enterSubPhaseA();
        FinalSequence fs = gl.finalSeq();

        check("round == 1", fs.round() == 1);
        check("safe square set", fs.safeSquare() != null);
        check("safe square on floor (spec §16 test 8)",
                gl.maze().isFloor(fs.safeSquare().col, fs.safeSquare().row));
        check("safe square is a maze corner",
                isMazeCorner(gl.maze(), fs.safeSquare()));
        check("not flashing at entry", !fs.isFlashing());
        check("round timer ~0", fs.roundTimer() < DT * 2);
        check("objective text (spec §5.2)",
                "Reach the safe square before the flash.".equals(gl.hud().objective));
        check("pac parked at spawn (8,11)",
                gl.pacMan().tileCol() == 8 && gl.pacMan().tileRow() == 11);
        check("fear == 0 after 9 kills (spec §14.2)", gl.hud().fear == 0);
    }

    /**
     * spec §16 test 9: being off the safe square when the flash fires
     * triggers DEATH.
     */
    static void testDeathWhenOffSafeSquare() {
        System.out.println("--- testDeathWhenOffSafeSquare ---");
        GameLogic gl = enterSubPhaseA();
        FinalSequence fs = gl.finalSeq();
        Point off = offSafeFloorTile(fs);
        teleportPac(gl, off.col, off.row);
        check("pac is off the safe square", !fs.isOnSafeSquare(off.col, off.row));

        int ticks = 0;
        while (gl.state() == GameState.SUB_PHASE_A && ticks < 800) {
            gl.tick(DT);
            ticks++;
        }
        check("DEATH after round expiry while off square",
                gl.state() == GameState.DEATH);
        check("died around the 10 s mark (±1 s)", ticks > 540 && ticks < 700);
    }

    /**
     * Standing on the safe square at flash time survives: the flash is
     * active for ~1 s, then round 2 begins with a FRESH safe square
     * (spec §18 "Safe square reuse").
     */
    static void testSurviveOneRoundAdvancesWithNewSquare() {
        System.out.println("--- testSurviveOneRoundAdvancesWithNewSquare ---");
        GameLogic gl = enterSubPhaseA();
        FinalSequence fs = gl.finalSeq();
        Point s1 = fs.safeSquare();
        teleportPac(gl, s1.col, s1.row);

        // Wait for the flash to fire.
        int ticks = 0;
        while (!fs.isFlashing() && gl.state() == GameState.SUB_PHASE_A && ticks < 800) {
            gl.tick(DT);
            ticks++;
        }
        check("flash fired while on safe square", fs.isFlashing());
        check("flash fired at ~10 s (±1 s)", ticks > 540 && ticks < 700);
        check("still SUB_PHASE_A (survived)", gl.state() == GameState.SUB_PHASE_A);

        // Wait for the flash to end → round 2.
        ticks = 0;
        while (fs.isFlashing() && gl.state() == GameState.SUB_PHASE_A && ticks < 120) {
            gl.tick(DT);
            ticks++;
        }
        check("flash lasted ~1 s (±0.5 s)", ticks > 30 && ticks < 90);
        check("round == 2 after flash", fs.round() == 2);
        check("fresh safe square set", fs.safeSquare() != null);
        check("safe square on floor",
                gl.maze().isFloor(fs.safeSquare().col, fs.safeSquare().row));
        check("safe square is a maze corner",
                isMazeCorner(gl.maze(), fs.safeSquare()));
    }

    /**
     * Surviving all three rounds → SUB_PHASE_B (commit 5c placeholder:
     * state + objective only for now).
     */
    static void testThreeRoundsThenSubPhaseB() {
        System.out.println("--- testThreeRoundsThenSubPhaseB ---");
        GameLogic gl = enterSubPhaseA();
        FinalSequence fs = gl.finalSeq();

        for (int targetRound = 1; targetRound <= 3; targetRound++) {
            // Chase the safe square: re-park onto it whenever it changes.
            Point s = fs.safeSquare();
            teleportPac(gl, s.col, s.row);
            int ticks = 0;
            while (gl.state() == GameState.SUB_PHASE_A && ticks < 1200) {
                if (!fs.isOnSafeSquare(gl.pacMan().tileCol(), gl.pacMan().tileRow())) {
                    // Round rolled over to a new square — move onto it.
                    s = fs.safeSquare();
                    teleportPac(gl, s.col, s.row);
                }
                gl.tick(DT);
                ticks++;
            }
            if (gl.state() != GameState.SUB_PHASE_A) break;
        }
        check("SUB_PHASE_B after surviving 3 rounds", gl.state() == GameState.SUB_PHASE_B);
        check("3 rounds elapsed", fs.round() >= 3);
        check("B objective (spec §5.3)", "Restore the pellets.".equals(gl.hud().objective));
    }

    /**
     * spec §16 test 13: fear rises at ~10/s during the Final Sequence
     * (spec §14.3 — constant rate, no ghost proximity involved).
     */
    static void testFearRises10PerSecond() {
        System.out.println("--- testFearRises10PerSecond ---");
        GameLogic gl = enterSubPhaseA();
        int fearAtEntry = gl.hud().fear;
        check("fear at entry is 0", fearAtEntry == 0);
        gl.tick(1.0);
        int fearAfter1s = gl.hud().fear;
        check("fear ≈ +10 after 1 s (spec §14.3)",
                fearAfter1s >= 9 && fearAfter1s <= 11);
        gl.tick(1.0);
        int fearAfter2s = gl.hud().fear;
        check("fear ≈ +20 after 2 s",
                fearAfter2s >= 18 && fearAfter2s <= 22);
    }

    /**
     * Pac-Man retains full keyboard control during Sub-Phase A (the maze
     * is the obstacle, spec §5.1).
     */
    static void testPacRetainsControl() {
        System.out.println("--- testPacRetainsControl ---");
        GameLogic gl = enterSubPhaseA();
        teleportPac(gl, 8, 11);
        int col0 = gl.pacMan().tileCol();
        gl.handleDirection(game.Direction.RIGHT);
        for (int i = 0; i < 30; i++) gl.tick(DT); // 0.5 s at 4.5 tiles/s ≈ 2.25 tiles
        check("pac moved right (col > " + col0 + ")", gl.pacMan().tileCol() > col0);
        check("still on floor", gl.maze().isFloor(gl.pacMan().tileCol(), gl.pacMan().tileRow()));
    }

    /**
     * The debug N-key route (MONSTER_REVEAL → SUB_PHASE_A) goes through
     * the same beginSubPhaseA setup.
     */
    static void testDebugSkipRouteEntersSubPhaseA() {
        System.out.println("--- testDebugSkipRouteEntersSubPhaseA ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.handleSkipNext(); // → STAGE2
        gl.handleSkipNext(); // → MONSTER_REVEAL
        gl.handleSkipNext(); // → SUB_PHASE_A
        check("SUB_PHASE_A via skip route", gl.state() == GameState.SUB_PHASE_A);
        check("round == 1", gl.finalSeq().round() == 1);
        check("safe square on floor",
                gl.maze().isFloor(gl.finalSeq().safeSquare().col,
                        gl.finalSeq().safeSquare().row));
        check("safe square is a maze corner",
                isMazeCorner(gl.maze(), gl.finalSeq().safeSquare()));
    }

    /**
     * Unit-level (spec §16 test 8): with a seeded RNG, every rolled safe
     * square is a valid floor tile at a maze corner, and across many
     * rounds several distinct corners appear (fresh position each round).
     */
    static void testUnitSafeSquareAlwaysCorner() {
        System.out.println("--- testUnitSafeSquareAlwaysCorner ---");
        Maze maze = new Maze();
        FinalSequence fs = new FinalSequence();
        fs.bind(maze, new Random(42));
        java.util.Set<String> seen = new java.util.HashSet<>();
        boolean allCorners = true;
        for (int i = 0; i < 12; i++) {
            fs.nextRound();
            Point p = fs.safeSquare();
            allCorners &= maze.isFloor(p.col, p.row) && isMazeCorner(maze, p);
            seen.add(p.col + "," + p.row);
        }
        check("every rolled square is a floor corner (12 rounds)", allCorners);
        check("fresh positions: ≥3 distinct corners in 12 rolls", seen.size() >= 3);
    }

    /**
     * Unit-level: one full round cycle — 10 s timer → flash fires
     * (survived, on the square) → 1 s flash → round 2 auto-starts.
     */
    static void testUnitRoundFlashCycle() {
        System.out.println("--- testUnitRoundFlashCycle ---");
        Maze maze = new Maze();
        FinalSequence fs = new FinalSequence();
        fs.bind(maze, new Random(7));
        fs.nextRound();
        Point s = fs.safeSquare();

        int out = FinalSequence.OUTCOME_CONTINUE;
        int ticks = 0;
        while (!fs.isFlashing() && ticks < 800) {
            out = fs.tick(DT, s.col, s.row);
            ticks++;
        }
        check("flash fired (on square)", fs.isFlashing());
        check("outcome was FLASH_FIRED", out == FinalSequence.OUTCOME_FLASH_FIRED);
        check("fired at ~10 s", ticks > 540 && ticks < 700);

        ticks = 0;
        while (fs.isFlashing() && ticks < 120) {
            fs.tick(DT, s.col, s.row);
            ticks++;
        }
        check("flash ended (~1 s)", ticks > 30 && ticks < 90);
        check("round advanced to 2 automatically", fs.round() == 2);
        check("new safe square on floor corner",
                maze.isFloor(fs.safeSquare().col, fs.safeSquare().row)
                        && isMazeCorner(maze, fs.safeSquare()));

        // Off-square variant: flash fire → DEATH outcome.
        FinalSequence fs2 = new FinalSequence();
        fs2.bind(maze, new Random(99));
        fs2.nextRound();
        Point off = offSafeFloorTile(fs2);
        int out2 = FinalSequence.OUTCOME_CONTINUE;
        ticks = 0;
        while (!fs2.isFlashing() && ticks < 800) {
            out2 = fs2.tick(DT, off.col, off.row);
            ticks++;
        }
        check("off-square flash → DEATH outcome (spec §16 test 9)",
                out2 == FinalSequence.OUTCOME_DEATH);
    }

    /**
     * Unit-level: surviving all three rounds yields OUTCOME_ALL_ROUNDS_DONE
     * when the final flash ends.
     */
    static void testUnitThreeRoundsAllDone() {
        System.out.println("--- testUnitThreeRoundsAllDone ---");
        Maze maze = new Maze();
        FinalSequence fs = new FinalSequence();
        fs.bind(maze, new Random(123));
        fs.nextRound();

        int out = FinalSequence.OUTCOME_CONTINUE;
        int roundsSeen = fs.round();
        int totalTicks = 0;
        while (out != FinalSequence.OUTCOME_ALL_ROUNDS_DONE && totalTicks < 5000) {
            Point s = fs.safeSquare();
            out = fs.tick(DT, s.col, s.row);
            totalTicks++;
            roundsSeen = fs.round();
        }
        check("ALL_ROUNDS_DONE after 3rd flash",
                out == FinalSequence.OUTCOME_ALL_ROUNDS_DONE);
        check("reached round 3", roundsSeen >= 3);
        // 3 rounds × (10 s + 1 s) ≈ 33 s ≈ 1980 ticks at 60 Hz (±margin).
        check("took ≈ 33 s total", totalTicks > 1700 && totalTicks < 2300);
    }
}
