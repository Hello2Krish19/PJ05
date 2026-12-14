import game.GameLogic;
import game.GameState;
import game.Point;

/**
 * Headless verification of the I-key invulnerability cheat (not in spec).
 *
 *   - I toggles {@code pacMan.invulnerable()}.
 *   - While active, Stage 1 ghost contact cannot kill Pac-Man
 *     ({@code checkGhostCollision()} short-circuits to false).
 *   - While active, an unsafe Sub-Phase A flash cannot kill Pac-Man
 *     ({@code OUTCOME_DEATH} is ignored); the FinalSequence machine keeps
 *     running, so the flash completes and the next round starts.
 *   - Without the cheat, both death routes still work (controls).
 *   - A restart clears the cheat (fresh Pac-Man starts with it off).
 */
public class InvulnTest {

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

    /** Enter SUB_PHASE_A the fast way: Stage 2 → 9 kills → 1 debug skip. */
    static GameLogic enterSubPhaseA() {
        GameLogic gl = new GameLogic();
        gl.handleStart();
        enterStage2(gl);
        for (int i = 0; i < 9; i++) killNextGhost(gl);
        gl.handleSkipNext(); // MONSTER_REVEAL → SUB_PHASE_A
        return gl;
    }

    /** Teleport Pac-Man onto a given tile, stopped. */
    static void teleportPac(GameLogic gl, int col, int row) {
        gl.pacMan().setTile(col, row);
        gl.pacMan().setProgress(0.0);
        gl.pacMan().setFacing(null);
        gl.pacMan().setDesired(null);
    }

    /** Park Pac-Man at (8,6) every tick so the flash finds him off-safe. */
    static void tickOffSafe(GameLogic gl, double seconds) {
        double elapsed = 0;
        while (elapsed < seconds - 1e-9) {
            teleportPac(gl, 8, 6);
            gl.tick(DT);
            elapsed += DT;
        }
    }

    // ── Tests ────────────────────────────────────────────────────────────

    public static void main(String[] args) {
        testToggle();
        testStage1GhostContactControl();
        testStage1GhostContactSurvives();
        testSubPhaseAFlashControl();
        testSubPhaseAFlashSurvives();
        testRestartClearsCheat();
        System.out.println();
        System.out.println("=== Results: " + passed + " passed, " + failed + " failed ===");
    }

    /** I toggles the flag on and off. */
    static void testToggle() {
        System.out.println("--- testToggle ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        check("flag starts off", !gl.pacMan().invulnerable());
        gl.handleInvulnerabilityToggle();
        check("toggle on", gl.pacMan().invulnerable());
        gl.handleInvulnerabilityToggle();
        check("toggle off", !gl.pacMan().invulnerable());
    }

    /** Control: without the cheat, Stage 1 ghost contact still kills. */
    static void testStage1GhostContactControl() {
        System.out.println("--- testStage1GhostContactControl ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        game.ghosts.Ghost g = null;
        for (game.ghosts.Ghost x : gl.ghosts().ghosts()) {
            if (x.alive()) { g = x; break; }
        }
        teleportPac(gl, g.tileCol(), g.tileRow());
        gl.tick(DT);
        check("no cheat: ghost contact → DEATH", gl.state() == GameState.DEATH);
    }

    /** With the cheat, Stage 1 ghost contact is harmless. */
    static void testStage1GhostContactSurvives() {
        System.out.println("--- testStage1GhostContactSurvives ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.handleInvulnerabilityToggle();
        game.ghosts.Ghost g = null;
        for (game.ghosts.Ghost x : gl.ghosts().ghosts()) {
            if (x.alive()) { g = x; break; }
        }
        teleportPac(gl, g.tileCol(), g.tileRow());
        gl.tick(DT);
        check("cheat: ghost contact → stays STAGE1", gl.state() == GameState.STAGE1);
        check("ghost still alive", g.alive());
        check("still invulnerable after contact", gl.pacMan().invulnerable());
    }

    /** Control: without the cheat, an unsafe flash in Sub-Phase A kills. */
    static void testSubPhaseAFlashControl() {
        System.out.println("--- testSubPhaseAFlashControl ---");
        GameLogic gl = enterSubPhaseA();
        check("entered SUB_PHASE_A", gl.state() == GameState.SUB_PHASE_A);
        tickOffSafe(gl, 10.5); // round expires at 10 s, flash fires off-safe
        check("no cheat: off-safe flash → DEATH", gl.state() == GameState.DEATH);
    }

    /**
     * With the cheat, the unsafe flash is survived: the FinalSequence
     * machine keeps running, the flash completes, round 2 begins.
     */
    static void testSubPhaseAFlashSurvives() {
        System.out.println("--- testSubPhaseAFlashSurvives ---");
        GameLogic gl = enterSubPhaseA();
        gl.handleInvulnerabilityToggle();
        check("round starts at 1", gl.finalSeq().round() == 1);
        tickOffSafe(gl, 12.0); // 10 s round + 1 s flash + 1 s of round 2
        check("cheat: off-safe flash → still SUB_PHASE_A",
                gl.state() == GameState.SUB_PHASE_A);
        check("flash survived, round advanced to 2", gl.finalSeq().round() == 2);
        check("still invulnerable after flash", gl.pacMan().invulnerable());
    }

    /** R restart: fresh Pac-Man, cheat off. */
    static void testRestartClearsCheat() {
        System.out.println("--- testRestartClearsCheat ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.handleInvulnerabilityToggle();
        check("cheat on before restart", gl.pacMan().invulnerable());
        gl.handleRestart();
        check("state TITLE", gl.state() == GameState.TITLE);
        check("cheat off after restart", !gl.pacMan().invulnerable());
    }
}
