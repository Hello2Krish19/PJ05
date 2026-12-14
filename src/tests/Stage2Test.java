import game.GameLogic;
import game.GameState;
import game.Point;
import game.ghosts.Ghost;

import java.util.ArrayList;
import java.util.List;

/**
 * Headless verification of commit 4d (spec §4.5, §3.6):
 *
 * Stage 2 completion → MONSTER_REVEAL 5-second wait → SUB_PHASE_A.
 *
 *   - When the 9th ghost is killed, state becomes MONSTER_REVEAL and a
 *     5-second hold begins (spec §4.5: "All nine ghosts killed → Wait
 *     5 seconds → Transition to Final Sequence").
 *   - During the hold nothing moves: all ghosts are dead and Pac-Man's
 *     movement state is frozen (facing/desired cleared).
 *   - When the hold completes, Pac-Man is parked at his spawn tile and
 *     the game enters SUB_PHASE_A (the reveal render itself is commit 5a).
 *   - Stage 1's pellet total is captured into totalPelletsCollected
 *     (spec §3.6: Sub-Phase B restores exactly that many pellets).
 */
public class Stage2Test {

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

    /**
     * Teleport Pac-Man onto the first alive ghost's anchor tile and tick
     * until that ghost is killed. After the first kill the survivors flee
     * (spec §4.4.2), so a single tick may not register the AABB overlap
     * (the ghost drifts a fraction of a tile before checkStage2Kills
     * runs); re-targeting each attempt always catches up within a few
     * ticks because the ghost is always near its anchor tile.
     *
     * Invariant verified: the recorded death position equals the ghost's
     * final (frozen, dead) tile.
     */
    static Ghost killNextGhost(GameLogic gl, String which) {
        Ghost g = null;
        for (Ghost x : gl.ghosts().ghosts()) {
            if (x.alive()) { g = x; break; }
        }
        if (g == null) {
            check(which + ": ghost found", false);
            return null;
        }
        int tries = 0;
        while (g.alive() && tries < 60) {
            gl.pacMan().setTile(g.tileCol(), g.tileRow());
            gl.pacMan().setProgress(0.0);
            gl.pacMan().setFacing(null);
            gl.pacMan().setDesired(null);
            gl.tick(DT);
            tries++;
        }
        check(which + ": killed within 60 ticks", !g.alive());
        List<Point> dp = gl.deathPositions();
        Point recorded = dp.get(dp.size() - 1);
        check(which + ": death position == ghost's final tile",
                recorded.equals(new Point(g.tileCol(), g.tileRow())));
        return g;
    }

    /** Enter Stage 2 the legitimate way: collect the final pellet. */
    static void enterStage2WithFullPellets(GameLogic gl) {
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

    public static void main(String[] args) {
        testAllNineKilledWaitsThenReveals();
        testPacFrozenDuringRevealHold();
        testSkipNextFromStage2RoutesThroughReveal();
        testResetClearsRevealState();
        System.out.println();
        System.out.println("=== Results: " + passed + " passed, " + failed + " failed ===");
    }

    /**
     * Full pipeline: STAGE2 (entered via the real pellet path) → kill all
     * nine → MONSTER_REVEAL → 5 s hold → SUB_PHASE_A at spawn.
     */
    static void testAllNineKilledWaitsThenReveals() {
        System.out.println("--- testAllNineKilledWaitsThenReveals ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        check("state is STAGE1", gl.state() == GameState.STAGE1);

        enterStage2WithFullPellets(gl);
        check("state is STAGE2 after last pellet", gl.state() == GameState.STAGE2);
        check("hud.pellets == 99", gl.hud().pellets == 99);
        check("9 ghosts alive", gl.ghosts().aliveCount() == 9);

        // Kill all nine one at a time.
        for (int i = 0; i < 9; i++) {
            killNextGhost(gl, "kill " + (i + 1));
            if (i < 8) {
                check("still STAGE2 after kill " + (i + 1),
                        gl.state() == GameState.STAGE2);
            }
        }

        check("state is MONSTER_REVEAL after 9th kill",
                gl.state() == GameState.MONSTER_REVEAL);
        check("stage2Kills == 9", gl.stage2Kills() == 9);
        check("9 death positions recorded", gl.deathPositions().size() == 9);
        check("totalPelletsCollected == 99 (spec §3.6)",
                gl.totalPelletsCollected() == 99);

        // The 5-second hold (spec §4.5): ticks up to 4.9 s must not advance.
        double revealStart = gl.monsterRevealStart();
        check("monsterRevealStart == elapsed at reveal",
                revealStart == gl.elapsed());
        for (int i = 0; i < (int) Math.floor(4.9 / DT); i++) gl.tick(DT);
        check("still MONSTER_REVEAL at ~4.9 s",
                gl.state() == GameState.MONSTER_REVEAL);

        // Cross the 5.0 s boundary → SUB_PHASE_A, pac parked at spawn.
        // (Loop a few ticks: float accumulation of 1/60 may land the diff
        // infinitesimally under 5.0 on the exact boundary tick.)
        int crossed = 0;
        while (gl.state() == GameState.MONSTER_REVEAL && crossed < 20) {
            gl.tick(DT);
            crossed++;
        }
        check("SUB_PHASE_A shortly after 4.9 s (≈5 s wait)",
                gl.state() == GameState.SUB_PHASE_A && crossed >= 6);
        check("pac parked at spawn (8,11)",
                gl.pacMan().tileCol() == 8 && gl.pacMan().tileRow() == 11);
        check("pac facing cleared", gl.pacMan().facing() == null);
    }

    /**
     * During the reveal hold Pac-Man must not drift: freeze the position,
     * tick through part of the 5 s, verify it is unchanged.
     */
    static void testPacFrozenDuringRevealHold() {
        System.out.println("--- testPacFrozenDuringRevealHold ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        enterStage2WithFullPellets(gl);
        for (int i = 0; i < 9; i++) killNextGhost(gl, "kill " + (i + 1));
        check("MONSTER_REVEAL", gl.state() == GameState.MONSTER_REVEAL);

        double x0 = gl.pacMan().pixelX(0), y0 = gl.pacMan().pixelY(0);
        for (int i = 0; i < (int) Math.floor(2.0 / DT); i++) gl.tick(DT);
        check("still MONSTER_REVEAL at ~2 s",
                gl.state() == GameState.MONSTER_REVEAL);
        check("pac position unchanged during hold",
                Math.abs(gl.pacMan().pixelX(0) - x0) < 1e-9
                        && Math.abs(gl.pacMan().pixelY(0) - y0) < 1e-9);
        check("no ghost moves during hold (all dead)",
                gl.ghosts().aliveCount() == 0);
    }

    /**
     * The debug N-key path (handleSkipNext) from STAGE2 must route through
     * the same reveal wait: record remaining ghosts, begin the hold, and
     * only advance to SUB_PHASE_A after 5 seconds.
     */
    static void testSkipNextFromStage2RoutesThroughReveal() {
        System.out.println("--- testSkipNextFromStage2RoutesThroughReveal ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.handleSkipNext(); // STAGE1 → STAGE2
        check("STAGE2", gl.state() == GameState.STAGE2);

        gl.handleSkipNext(); // STAGE2 → MONSTER_REVEAL (debug path)
        check("MONSTER_REVEAL after skip", gl.state() == GameState.MONSTER_REVEAL);
        check("9 death positions recorded by skip", gl.deathPositions().size() == 9);
        check("no survivors", gl.ghosts().aliveCount() == 0);
        check("totalPelletsCollected == hud.pellets (0 here — no pellets eaten)",
                gl.totalPelletsCollected() == gl.hud().pellets);

        for (int i = 0; i < (int) Math.floor(4.99 / DT); i++) gl.tick(DT);
        check("still MONSTER_REVEAL before 5 s",
                gl.state() == GameState.MONSTER_REVEAL);
        while (gl.state() == GameState.MONSTER_REVEAL) gl.tick(DT);
        check("SUB_PHASE_A after 5 s", gl.state() == GameState.SUB_PHASE_A);
    }

    /** reset() must clear the new commit-4d fields (spec §18). */
    static void testResetClearsRevealState() {
        System.out.println("--- testResetClearsRevealState ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.handleSkipNext(); // → STAGE2
        gl.handleSkipNext(); // → MONSTER_REVEAL
        check("precondition: MONSTER_REVEAL", gl.state() == GameState.MONSTER_REVEAL);
        gl.handleRestart();
        check("reset → TITLE", gl.state() == GameState.TITLE);
        check("reset clears totalPelletsCollected",
                gl.totalPelletsCollected() == 0);
        check("reset clears monsterRevealStart",
                gl.monsterRevealStart() == 0.0);
        check("reset clears deathPositions", gl.deathPositions().isEmpty());
    }
}
