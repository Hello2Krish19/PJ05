import game.GameLogic;
import game.GameState;

/**
 * Headless verification of commit 5d (spec §5.4, §9.3, §15): Sub-Phase C
 * guilt countdown → ending reveal → win screen.
 *
 *   - Sub-Phase C is a 10 s countdown. Guilt climbs quadratically,
 *     {@code guilt(t) = 5·t²} (spec §15.1): 125 at t=5, 500 at t=10.
 *     Spec §16 test 12 — guilt at t=5 is strictly less than at t=10.
 *   - At 10 s the ENDING reveal begins: the nine ghosts return as grey,
 *     non-interactive sprites at the Stage 2 spawn row (row 1) — the
 *     user-requested shortcut in place of recorded death positions.
 *   - After the reveal's ~2.5 s (flash → hold → fade) the state is WIN.
 *   - WIN carries the real HUD values (guilt 500, pellets) and restart
 *     clears everything back to the TITLE/Stage-1 baseline.
 */
public class EndingTest {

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
        gl.hud().pellets = 98;
        for (int r = 0; r < gl.maze().rows(); r++) {
            for (int c = 0; c < gl.maze().cols(); c++) {
                if (gl.maze().hasPellet(c, r) && !(c == 8 && r == 11)) {
                    gl.maze().removePellet(c, r);
                }
            }
        }
        gl.tick(0.016);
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
     * Fast route to SUB_PHASE_C: Stage 2 → 9 kills → MONSTER_REVEAL →
     * 3 debug skips (A → B → C).
     */
    static GameLogic enterSubPhaseC() {
        GameLogic gl = new GameLogic();
        gl.handleStart();
        enterStage2(gl);
        for (int i = 0; i < 9; i++) killNextGhost(gl);
        gl.handleSkipNext(); // MONSTER_REVEAL → SUB_PHASE_A
        gl.handleSkipNext(); // SUB_PHASE_A → SUB_PHASE_B
        gl.handleSkipNext(); // SUB_PHASE_B → SUB_PHASE_C
        return gl;
    }

    // ── Tests ────────────────────────────────────────────────────────────

    public static void main(String[] args) {
        testGuiltAccelerates();
        testSubPhaseCReachesEnding();
        testEndingGreyGhosts();
        testEndingReachesWin();
        testWinCarriesHudValues();
        testRestartClearsEnding();
        System.out.println();
        System.out.println("=== Results: " + passed + " passed, " + failed + " failed ===");
    }

    /**
     * Spec §16 test 12: guilt(t) = 5·t². Value at t=5 (125) is strictly
     * less than at t=10 (500) — the accelerating (quadratic) rate.
     */
    static void testGuiltAccelerates() {
        System.out.println("--- testGuiltAccelerates ---");
        GameLogic gl = enterSubPhaseC();
        check("entered SUB_PHASE_C", gl.state() == GameState.SUB_PHASE_C);
        check("guilt visible in C (spec §6.2)", gl.hud().showGuilt);
        gl.tick(5.0);
        int at5 = gl.hud().guilt;
        check("guilt at t=5 == 125 (5·25)", at5 == 125);
        gl.tick(5.0); // now t=10 → ending begins, guilt clamped at 500
        int at10 = gl.hud().guilt;
        check("guilt at t=10 == 500 (5·100)", at10 == 500);
        check("accelerating: guilt(5) < guilt(10)", at5 < at10);
    }

    /** At the 10 s end of Sub-Phase C the ENDING reveal begins. */
    static void testSubPhaseCReachesEnding() {
        System.out.println("--- testSubPhaseCReachesEnding ---");
        GameLogic gl = enterSubPhaseC();
        gl.tick(10.0);
        check("10 s → ENDING", gl.state() == GameState.ENDING);
        check("endingStart recorded", gl.endingStart() > 0);
    }

    /**
     * Spec §5.4 step 2 (user-requested shortcut): nine grey, non-interactive
     * ghosts at the Stage 2 spawn row (row 1), same small-ghost pattern.
     */
    static void testEndingGreyGhosts() {
        System.out.println("--- testEndingGreyGhosts ---");
        GameLogic gl = enterSubPhaseC();
        gl.tick(10.0); // → ENDING
        java.util.List<game.ghosts.Ghost> gs = gl.ghosts().ghosts();
        check("nine ending ghosts", gs.size() == 9);
        int grey = 0, row1 = 0, still = 0, small = 0;
        for (game.ghosts.Ghost g : gs) {
            int rgb = g.color().getRGB() & 0xffffff;
            if (rgb == 0x999999) grey++;
            if (g.tileRow() == 1) row1++;
            if (!g.moving() && !g.fleeing()) still++;
            if (g.small()) small++;
        }
        check("all grey (0x999999)", grey == 9);
        check("all on row 1 (Stage 2 spawn row)", row1 == 9);
        check("all non-interactive (not moving/fleeing)", still == 9);
        check("small-ghost pattern kept (3 small)", small == 3);
    }

    /** After the reveal's ~2.5 s the state is WIN. */
    static void testEndingReachesWin() {
        System.out.println("--- testEndingReachesWin ---");
        GameLogic gl = enterSubPhaseC();
        gl.tick(10.0); // → ENDING
        gl.tick(2.6);
        check("ENDING + 2.6 s → WIN", gl.state() == GameState.WIN);
    }

    /** WIN carries the real HUD values (spec §9.3). */
    static void testWinCarriesHudValues() {
        System.out.println("--- testWinCarriesHudValues ---");
        GameLogic gl = enterSubPhaseC();
        gl.tick(10.0); // C countdown → ENDING (endingStart set at end of this tick)
        gl.tick(2.6);  // ENDING reveal (~2.5 s) → WIN
        check("state WIN", gl.state() == GameState.WIN);
        check("guilt 500 at win (spec §15.1)", gl.hud().guilt == 500);
        check("guilt still shown", gl.hud().showGuilt);
        check("pellets counter preserved (0 restored in B via skip path)",
                gl.hud().pellets == 99);
    }

    /** R restart: full reset back to the TITLE / Stage-1 baseline. */
    static void testRestartClearsEnding() {
        System.out.println("--- testRestartClearsEnding ---");
        GameLogic gl = enterSubPhaseC();
        gl.tick(10.0); // C → ENDING
        gl.tick(2.6);  // → WIN
        gl.handleRestart();
        check("state TITLE", gl.state() == GameState.TITLE);
        check("guilt cleared", gl.hud().guilt == 0);
        check("showGuilt cleared", !gl.hud().showGuilt);
        check("ending ghosts cleared (back to Stage 1 trio)",
                gl.ghosts().ghosts().size() == 3);
        check("cheat-free: superSpeed off", !gl.pacMan().superSpeed());
        check("cheat-free: invulnerable off", !gl.pacMan().invulnerable());
    }
}
