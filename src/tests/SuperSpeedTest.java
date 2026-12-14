import game.Direction;
import game.GameLogic;
import game.GameState;

/**
 * Headless verification of the F-key super-speed cheat (not in spec).
 *
 *   - F toggles {@code pacMan.superSpeed()}; the effective speed becomes
 *     2× the base (linear in the base, so it composes with proximity
 *     modulation: the whole derived speed doubles).
 *   - With no ghosts, the cheat moves Pac-Man exactly twice as far in the
 *     same time (3 tiles vs 6 tiles per second in Stage 1).
 *   - Toggling off restores the plain base.
 *   - The cheat carries into the Final Sequence (4.5 → 9.0 tiles/s).
 *   - A restart clears the cheat (fresh Pac-Man starts with it off).
 */
public class SuperSpeedTest {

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

    public static void main(String[] args) {
        testToggleDoublesEffectiveSpeed();
        testMovementTwiceAsFar();
        testToggleOffRestores();
        testCheatCarriesIntoFinalSequence();
        testRestartClearsCheat();
        System.out.println();
        System.out.println("=== Results: " + passed + " passed, " + failed + " failed ===");
    }

    /** F doubles the effective speed, whatever proximity modulation produced. */
    static void testToggleDoublesEffectiveSpeed() {
        System.out.println("--- testToggleDoublesEffectiveSpeed ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.ghosts().clear(); // no ghosts → effective == plain base
        gl.handleDirection(Direction.RIGHT);
        gl.tick(DT);
        double normal = gl.pacMan().speedTiles();
        check("normal effective == base (3.0)", Math.abs(normal - 3.0) < 1e-9);

        gl.handleSuperSpeedToggle();
        gl.tick(DT);
        check("superSpeed flag on", gl.pacMan().superSpeed());
        check("effective doubled (6.0)",
                Math.abs(gl.pacMan().speedTiles() - 2 * normal) < 1e-9);
    }

    /** Same wall-clock time, twice the tiles covered (Stage 1, no ghosts). */
    static void testMovementTwiceAsFar() {
        System.out.println("--- testMovementTwiceAsFar ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.ghosts().clear();
        gl.handleDirection(Direction.RIGHT);
        gl.tick(1.0);
        int tilesNormal = gl.pacMan().tileCol() - 8;
        check("1 s at base covers 3 tiles", tilesNormal == 3);

        GameLogic gl2 = new GameLogic();
        gl2.handleStart();
        gl2.ghosts().clear();
        gl2.handleSuperSpeedToggle();
        gl2.handleDirection(Direction.RIGHT);
        gl2.tick(1.0);
        int tilesBoosted = gl2.pacMan().tileCol() - 8;
        check("1 s with cheat covers 6 tiles", tilesBoosted == 6);
        check("exactly 2× the distance", tilesBoosted == 2 * tilesNormal);
    }

    /** Toggling F again restores the plain base speed. */
    static void testToggleOffRestores() {
        System.out.println("--- testToggleOffRestores ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.ghosts().clear();
        gl.handleSuperSpeedToggle();
        gl.tick(DT);
        check("on: 6.0", Math.abs(gl.pacMan().speedTiles() - 6.0) < 1e-9);
        gl.handleSuperSpeedToggle();
        gl.tick(DT);
        check("off: flag cleared", !gl.pacMan().superSpeed());
        check("off: 3.0 again", Math.abs(gl.pacMan().speedTiles() - 3.0) < 1e-9);
    }

    /** In the ghost-free Final Sequence the cheat runs at 2× 4.5 = 9.0 tiles/s. */
    static void testCheatCarriesIntoFinalSequence() {
        System.out.println("--- testCheatCarriesIntoFinalSequence ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.hud().pellets = 98;
        for (int r = 0; r < gl.maze().rows(); r++)
            for (int c = 0; c < gl.maze().cols(); c++)
                if (gl.maze().hasPellet(c, r) && !(c == 8 && r == 11))
                    gl.maze().removePellet(c, r);
        gl.tick(0.016); // → STAGE2
        for (int i = 0; i < 9; i++) {
            game.ghosts.Ghost g = null;
            for (game.ghosts.Ghost x : gl.ghosts().ghosts())
                if (x.alive()) { g = x; break; }
            int tries = 0;
            while (g != null && g.alive() && tries < 60) {
                gl.pacMan().setTile(g.tileCol(), g.tileRow());
                gl.pacMan().setProgress(0.0);
                gl.pacMan().setFacing(null);
                gl.pacMan().setDesired(null);
                gl.tick(DT);
                tries++;
            }
        }
        gl.handleSkipNext(); // MONSTER_REVEAL → SUB_PHASE_A (pac parked)
        gl.handleSuperSpeedToggle();
        gl.handleSkipNext(); // SUB_PHASE_A → SUB_PHASE_B
        gl.tick(DT);
        check("Final Sequence cheat speed 9.0",
                Math.abs(gl.pacMan().speedTiles() - 9.0) < 1e-9);
    }

    /** R restart: fresh Pac-Man, cheat off. */
    static void testRestartClearsCheat() {
        System.out.println("--- testRestartClearsCheat ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.handleSuperSpeedToggle();
        check("cheat on before restart", gl.pacMan().superSpeed());
        gl.handleRestart();
        check("state TITLE", gl.state() == GameState.TITLE);
        check("cheat off after restart", !gl.pacMan().superSpeed());
        check("base back to 3.0",
                Math.abs(gl.pacMan().baseSpeedTiles() - 3.0) < 1e-9);
    }
}
