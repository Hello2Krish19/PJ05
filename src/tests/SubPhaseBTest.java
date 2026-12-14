import game.FinalSequence;
import game.GameLogic;
import game.GameState;
import game.Point;

import java.util.ArrayList;
import java.util.List;

/**
 * Headless verification of commit 5c (spec §5.3, §10, §14.3, §16 tests 10/11):
 *
 * Sub-Phase B — pellet restoration.
 *
 *   - Entering SUB_PHASE_B resets the {@code Pellets} counter to Stage 1's
 *     total ({@code totalPelletsCollected}) and starts with an empty
 *     restored set (spec §5.3).
 *   - The first time Pac-Man is at the center of a floor tile, a pellet is
 *     "dropped" there and the counter decrements. Re-entering an already
 *     restored tile does nothing — no duplicates (spec §16 test 10).
 *   - The counter always equals {@code totalPelletsCollected − restored}
 *     (spec §16 test 11).
 *   - Wall tiles are never restored.
 *   - Restoring all 99 floor tiles → SUB_PHASE_C (spec §10), with the
 *     Sub-Phase C objective (placeholder for commit 5d).
 *   - Fear rises at the constant Final Sequence rate of 10/s
 *     (spec §14.3, §16 test 13).
 *   - No ghosts are present during the Final Sequence (spec §18).
 *
 * Entry routes: the debug N-key skip chain (fast) and the legitimate
 * pipeline (Stage 1 last pellet → Stage 2 → 9 kills → 5 s hold →
 * three survived Sub-Phase A rounds).
 */
public class SubPhaseBTest {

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

    // ── Entry helpers (same pattern as SubPhaseATest) ─────────────────────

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

    /** Teleport Pac-Man onto a given tile, stopped. */
    static void teleportPac(GameLogic gl, int col, int row) {
        gl.pacMan().setTile(col, row);
        gl.pacMan().setProgress(0.0);
        gl.pacMan().setFacing(null);
        gl.pacMan().setDesired(null);
    }

    /**
     * Fast entry: Stage 1 last pellet → Stage 2 → 9 kills (which auto-enters
     * MONSTER_REVEAL), then the debug N-key chain
     * MONSTER_REVEAL → SUB_PHASE_A → SUB_PHASE_B. Pac-Man is parked at the
     * spawn tile (8,11) by the MONSTER_REVEAL skip, so on entry he sits at a
     * tile center.
     */
    static GameLogic enterSubPhaseB() {
        GameLogic gl = new GameLogic();
        gl.handleStart();
        enterStage2(gl);
        for (int i = 0; i < 9; i++) killNextGhost(gl);
        // 9th kill auto-enters MONSTER_REVEAL (spec §4.5).
        gl.handleSkipNext(); // MONSTER_REVEAL → SUB_PHASE_A (pac parked at spawn)
        gl.handleSkipNext(); // SUB_PHASE_A → SUB_PHASE_B (commit 5c real logic)
        return gl;
    }

    /**
     * Legitimate entry: full pipeline through three survived Sub-Phase A
     * rounds (teleporting Pac-Man onto the safe square whenever it changes).
     */
    static GameLogic enterSubPhaseBLegit() {
        GameLogic gl = new GameLogic();
        gl.handleStart();
        enterStage2(gl);
        for (int i = 0; i < 9; i++) killNextGhost(gl);
        gl.tick(5.1); // 5 s reveal hold → SUB_PHASE_A
        FinalSequence fs = gl.finalSeq();
        int ticks = 0;
        while (gl.state() == GameState.SUB_PHASE_A && ticks < 3000) {
            if (!fs.isOnSafeSquare(gl.pacMan().tileCol(), gl.pacMan().tileRow())) {
                Point s = fs.safeSquare();
                teleportPac(gl, s.col, s.row);
            }
            gl.tick(DT);
            ticks++;
        }
        return gl;
    }

    /** True when no ghost in the maze is alive (spec §18). */
    static boolean allGhostsDead(GameLogic gl) {
        for (game.ghosts.Ghost g : gl.ghosts().ghosts()) {
            if (g.alive()) return false;
        }
        return true;
    }

    // ── Tests ────────────────────────────────────────────────────────────

    public static void main(String[] args) {
        testEntryState();
        testFirstEntryDropsPellet();
        testNoDuplicates();
        testCounterTracksRestored();
        testWallTileNotRestored();
        testCompletionEntersSubPhaseC();
        testFearRisesInSubPhaseB();
        testLegitEntryAfterThreeRounds();
        testRestoredAccessorUnmodifiable();
        System.out.println();
        System.out.println("=== Results: " + passed + " passed, " + failed + " failed ===");
    }

    /** Entry invariants (spec §5.3): counter reset to the Stage 1 total. */
    static void testEntryState() {
        System.out.println("--- testEntryState ---");
        GameLogic gl = enterSubPhaseB();
        check("state SUB_PHASE_B", gl.state() == GameState.SUB_PHASE_B);
        check("objective (spec §5.3)", "Restore the pellets.".equals(gl.hud().objective));
        check("counter reset to Stage 1 total (99)", gl.hud().pellets == 99);
        check("nothing restored yet", gl.restoredPellets().isEmpty());
    }

    /** The first time Pac-Man is at a floor-tile center, a pellet drops. */
    static void testFirstEntryDropsPellet() {
        System.out.println("--- testFirstEntryDropsPellet ---");
        GameLogic gl = enterSubPhaseB();
        // Pac is parked at spawn (8,11), already at tile center: the first
        // Sub-Phase B tick restores that tile.
        gl.tick(DT);
        check("spawn tile restored on first tick",
                gl.restoredPellets().contains(new Point(8, 11)));
        check("counter decremented to 98", gl.hud().pellets == 98);

        // Walk onto a new floor tile (open corridor row 11).
        teleportPac(gl, 9, 11);
        gl.tick(DT);
        check("second tile restored", gl.restoredPellets().contains(new Point(9, 11)));
        check("counter decremented to 97", gl.hud().pellets == 97);
        check("exactly two tiles restored", gl.restoredPellets().size() == 2);
    }

    /** spec §16 test 10: re-entering a restored tile drops nothing. */
    static void testNoDuplicates() {
        System.out.println("--- testNoDuplicates (spec §16 test 10) ---");
        GameLogic gl = enterSubPhaseB();
        gl.tick(DT); // restore the spawn tile
        int count = gl.restoredPellets().size();
        int pellets = gl.hud().pellets;
        // Simulate back-and-forth walking over the same tile: each tick
        // sees Pac-Man at center on an already-restored floor tile.
        for (int i = 0; i < 10; i++) {
            teleportPac(gl, 8, 11);
            gl.tick(DT);
        }
        check("no new tiles restored after revisits",
                gl.restoredPellets().size() == count);
        check("counter unchanged after revisits", gl.hud().pellets == pellets);
    }

    /** spec §16 test 11: the counter tracks the restored count exactly. */
    static void testCounterTracksRestored() {
        System.out.println("--- testCounterTracksRestored (spec §16 test 11) ---");
        GameLogic gl = enterSubPhaseB();
        int total = gl.totalPelletsCollected();
        int[][] tiles = { {9, 11}, {10, 11}, {11, 11} };
        for (int[] t : tiles) {
            teleportPac(gl, t[0], t[1]);
            gl.tick(DT);
        }
        check("three tiles restored", gl.restoredPellets().size() == 3);
        check("pellets == total - restored (" + (total - 3) + ")",
                gl.hud().pellets == total - 3);
    }

    /** Only floor tiles can be restored; walls are ignored. */
    static void testWallTileNotRestored() {
        System.out.println("--- testWallTileNotRestored ---");
        GameLogic gl = enterSubPhaseB();
        teleportPac(gl, 0, 0); // outer wall border
        gl.tick(DT);
        check("wall tile not restored", !gl.restoredPellets().contains(new Point(0, 0)));
        check("counter still at total (99)", gl.hud().pellets == 99);
    }

    /** Restoring every floor tile completes the phase (spec §10). */
    static void testCompletionEntersSubPhaseC() {
        System.out.println("--- testCompletionEntersSubPhaseC ---");
        GameLogic gl = enterSubPhaseB();
        List<Point> floor = new ArrayList<>();
        for (int r = 0; r < gl.maze().rows(); r++) {
            for (int c = 0; c < gl.maze().cols(); c++) {
                if (gl.maze().isFloor(c, r)) floor.add(new Point(c, r));
            }
        }
        check("99 floor tiles", floor.size() == 99);
        for (Point p : floor) {
            if (gl.state() != GameState.SUB_PHASE_B) break;
            teleportPac(gl, p.col, p.row);
            gl.tick(DT);
        }
        check("SUB_PHASE_C after all pellets restored",
                gl.state() == GameState.SUB_PHASE_C);
        check("all 99 tiles restored", gl.restoredPellets().size() == 99);
        check("counter at 0", gl.hud().pellets == 0);
        check("Sub-Phase C objective (spec §5.4)",
                "You thought your guilt would save you.".equals(gl.hud().objective));
    }

    /** spec §16 test 13 / §14.3: fear rises at a constant 10/s in Sub-Phase B. */
    static void testFearRisesInSubPhaseB() {
        System.out.println("--- testFearRisesInSubPhaseB (spec §14.3) ---");
        GameLogic gl = enterSubPhaseB(); // skip route: no ticks in A → fear 0
        check("fear at entry is 0", gl.hud().fear == 0);
        gl.tick(1.0);
        check("fear ≈ +10 after 1 s", gl.hud().fear >= 9 && gl.hud().fear <= 11);
        gl.tick(1.0);
        check("fear ≈ +20 after 2 s", gl.hud().fear >= 18 && gl.hud().fear <= 22);
    }

    /** The legitimate route (three survived Sub-Phase A rounds) enters B clean. */
    static void testLegitEntryAfterThreeRounds() {
        System.out.println("--- testLegitEntryAfterThreeRounds ---");
        GameLogic gl = enterSubPhaseBLegit();
        check("state SUB_PHASE_B (legit route)", gl.state() == GameState.SUB_PHASE_B);
        check("objective (spec §5.3)", "Restore the pellets.".equals(gl.hud().objective));
        check("counter reset to Stage 1 total",
                gl.hud().pellets == gl.totalPelletsCollected());
        check("nothing restored yet", gl.restoredPellets().isEmpty());
        check("no ghosts alive (spec §18)", allGhostsDead(gl));
    }

    /** The accessor exposes an unmodifiable view (tests can't cheat). */
    static void testRestoredAccessorUnmodifiable() {
        System.out.println("--- testRestoredAccessorUnmodifiable ---");
        GameLogic gl = enterSubPhaseB();
        boolean threw = false;
        try {
            gl.restoredPellets().add(new Point(1, 1));
        } catch (UnsupportedOperationException e) {
            threw = true;
        }
        check("restoredPellets() is unmodifiable", threw);
    }
}
