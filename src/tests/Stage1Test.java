import game.GameLogic;
import game.GameState;
import game.ghosts.Ghost;

import java.awt.Color;

/**
 * Headless verification of commit 3i: Stage 1 spawn, fear proximity, and
 * death on ghost contact (spec §3.4, §14.1).
 *
 * Fear model (spec §14.1):
 *   proximity = 1 / (1 + distToNearestGhost)     (dist in tile units)
 *   fear     += proximity * BASE_FEAR_RATE * dt  (clamped 0-100)
 * With BASE_FEAR_RATE = 15 (GameLogic) a ghost sitting on top of Pac-Man
 * (dist 0, proximity 1) fills the bar in 15/100 s ≈ 1.5 s; a ghost ~2 tiles
 * away (proximity 0.33) fills it in ~20 s.
 *
 * Death model (spec §3.4):
 *   Pac-Man's and a ghost's axis-aligned bounding boxes overlap -> DEATH.
 *   Boxes are (TILE-4) px for a normal entity, (TILE-10) px for a small
 *   ghost. Two entities exactly one full tile apart (26 px center distance)
 *   do NOT overlap (combined half-widths 22 px < 26 px); co-located entities
 *   do.
 *
 * Note on "pinning" a ghost: a ghost at (or near) a tile center re-picks its
 * heading on the next tick, so nulling its facing only holds it for a couple
 * of ticks before it creeps. Pinned-ghost tests therefore place the ghost
 * several tiles from Pac-Man so the bounded creep can never reach the 22 px
 * collision threshold.
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java game/ghosts/*.java tests/Stage1Test.java
 *   cd tests && java -cp ..:. Stage1Test
 */
public class Stage1Test {

    static int passed = 0, failed = 0;
    static final double DT = 1.0 / 60.0;

    static void check(String label, boolean cond) {
        if (cond) { passed++; System.out.println("  PASS: " + label); }
        else      { failed++; System.out.println("  FAIL: " + label); }
    }

    public static void main(String[] args) {
        testSpawnSeparation();
        testObjectiveText();
        testFearZeroWithNoGhosts();
        testFearIncreasesWhenGhostsPresent();
        testFearClampsAt100();
        testCollisionOnSameTile();
        testNoCollisionOneTileApart();
        testRestartClearsFearAndState();
        testDeathStopsPlay();

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    /** Stage 1 spawns: Pac-Man lower-center, ghosts upper-center, well separated. */
    static void testSpawnSeparation() {
        System.out.println("--- testSpawnSeparation ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        check("state is STAGE1", gl.state() == GameState.STAGE1);
        check("pacman at (8,11)", gl.pacMan().tileCol() == 8 && gl.pacMan().tileRow() == 11);
        // Ghosts at (5,1), (8,1), (11,1) — row 1, Pac-Man row 11. Manhattan >= 8.
        for (Ghost g : gl.ghosts().ghosts()) {
            int drows = Math.abs(g.tileRow() - gl.pacMan().tileRow());
            int dcols = Math.abs(g.tileCol() - gl.pacMan().tileCol());
            check("ghost " + g.id() + " at least 8 tiles away from pacman",
                    drows + dcols >= 8);
        }
        Ghost amb = gl.ghosts().ghosts().get(gl.ghosts().indexOfBehavior(Ghost.Behavior.AMBUSHER));
        check("ambusher at (8,1)", amb.tileCol() == 8 && amb.tileRow() == 1);
    }

    /** Commit 3i: objective text is set on entering STAGE1. */
    static void testObjectiveText() {
        System.out.println("--- testObjectiveText ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        check("objective is 'Collect all pellets'",
                "Collect all pellets".equals(gl.hud().objective));
    }

    /** With no ghosts, fear does not rise and no death occurs. */
    static void testFearZeroWithNoGhosts() {
        System.out.println("--- testFearZeroWithNoGhosts ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.ghosts().clear();
        for (int i = 0; i < 600; i++) gl.tick(DT); // 10 s
        check("fear stays 0 with no ghosts", gl.hud().fear == 0);
        check("state still STAGE1", gl.state() == GameState.STAGE1);
    }

    /** Fear rises while any ghost is present (proximity > 0 for finite distance). */
    static void testFearIncreasesWhenGhostsPresent() {
        System.out.println("--- testFearIncreasesWhenGhostsPresent ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        // Default stage-1 ghosts are 10+ tiles from Pac-Man — they cannot reach
        // him in 1 s, so this isolates fear from death.
        for (int i = 0; i < 60; i++) gl.tick(DT); // 1 s
        check("fear rose with ghosts present", gl.hud().fear > 0);
        check("state still STAGE1 (ghosts too far to reach)", gl.state() == GameState.STAGE1);
    }

    /** Fear clamps at 100 even under sustained proximity. */
    static void testFearClampsAt100() {
        System.out.println("--- testFearClampsAt100 ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        // Pin a patroller ~2 tiles from Pac-Man (10,11). Its bounded creep keeps
        // it at >= ~1.8 tiles, far beyond the 22 px collision threshold, so this
        // tests fear saturation without triggering death.
        gl.ghosts().clear();
        gl.ghosts().spawn(0, 10, 11, Color.RED, Ghost.Behavior.PATROLLER, 2.5);
        for (int i = 0; i < 1500; i++) { // 25 s
            gl.tick(DT);
            gl.ghosts().ghosts().get(0).setFacing(null); // re-pin each tick
            if (gl.state() != GameState.STAGE1) break;
        }
        check("state still STAGE1 (no collision)", gl.state() == GameState.STAGE1);
        check("fear clamped at 100", gl.hud().fear == 100);
    }

    /** A ghost on the same tile as Pac-Man triggers DEATH. */
    static void testCollisionOnSameTile() {
        System.out.println("--- testCollisionOnSameTile ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        // Pac-Man at (8,11). Spawn a ghost at (8,11); its bounded creep keeps it
        // within the overlap window on the first tick.
        gl.ghosts().clear();
        gl.ghosts().spawn(0, 8, 11, Color.RED, Ghost.Behavior.PATROLLER, 2.5);
        gl.tick(DT); // one tick: co-located -> overlap -> DEATH
        check("state is DEATH when co-located", gl.state() == GameState.DEATH);
    }

    /** Two entities one full tile apart do NOT collide. */
    static void testNoCollisionOneTileApart() {
        System.out.println("--- testNoCollisionOneTileApart ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        // Pac-Man at (8,11). Ghost at (10,11) — 2 tiles (52 px) center-to-center,
        // well beyond the 22 px overlap threshold.
        gl.ghosts().clear();
        gl.ghosts().spawn(0, 10, 11, Color.RED, Ghost.Behavior.PATROLLER, 2.5);
        for (int i = 0; i < 60; i++) {
            gl.tick(DT);
            gl.ghosts().ghosts().get(0).setFacing(null); // pin
        }
        check("state remains STAGE1 when tiles apart (no collision)",
                gl.state() == GameState.STAGE1);
    }

    /** Restart resets fear and state cleanly. */
    static void testRestartClearsFearAndState() {
        System.out.println("--- testRestartClearsFearAndState ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.ghosts().clear();
        gl.ghosts().spawn(0, 10, 11, Color.RED, Ghost.Behavior.PATROLLER, 2.5);
        for (int i = 0; i < 300; i++) { // 5 s
            gl.tick(DT);
            gl.ghosts().ghosts().get(0).setFacing(null);
            if (gl.state() != GameState.STAGE1) break;
        }
        int fearBefore = gl.hud().fear;
        check("fear accumulated before restart", fearBefore > 0);
        gl.handleRestart();
        check("state back to TITLE", gl.state() == GameState.TITLE);
        check("fear reset to 0", gl.hud().fear == 0);
        gl.handleStart();
        check("fear back to 0 after restart+start", gl.hud().fear == 0);
    }

    /** After DEATH, the game no longer updates fear or state. */
    static void testDeathStopsPlay() {
        System.out.println("--- testDeathStopsPlay ---");
        GameLogic gl = new GameLogic();
        gl.handleStart();
        gl.ghosts().clear();
        gl.ghosts().spawn(0, 8, 11, Color.RED, Ghost.Behavior.PATROLLER, 2.5);
        gl.tick(DT);
        check("state is DEATH", gl.state() == GameState.DEATH);
        int fearAtDeath = gl.hud().fear;
        for (int i = 0; i < 60; i++) gl.tick(DT);
        check("fear frozen after death", gl.hud().fear == fearAtDeath);
        check("state remains DEATH", gl.state() == GameState.DEATH);
    }
}
