import game.GameLogic;
import game.GameState;
import game.ghosts.Ghost;
import game.ghosts.GhostManager;

import java.awt.Color;
import java.util.List;

/**
 * Headless verification of commit 3d: Ghost entity + GhostManager + spawn.
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java game/ghosts/*.java tests/GhostTest.java
 *   cd tests && java -cp ..:. GhostTest
 */
public class GhostTest {

    static int passed = 0, failed = 0;

    static void check(String label, boolean cond) {
        if (cond) { passed++; System.out.println("  PASS: " + label); }
        else      { failed++; System.out.println("  FAIL: " + label); }
    }

    public static void main(String[] args) {
        testSpawnCount();
        testSpawnPositions();
        testSpawnBehaviors();
        testSpawnColors();
        testSpawnSpeed();
        testGhostsAlive();
        testGhostPixelPosition();
        testRestartResetsGhosts();

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    /** 3 ghosts spawned in Stage 1. */
    static void testSpawnCount() {
        System.out.println("--- testSpawnCount ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        check("3 ghosts spawned", mgr.ghosts().size() == 3);
    }

    /** Ghosts at (5,1), (8,1), (11,1) — upper-center, well separated. */
    static void testSpawnPositions() {
        System.out.println("--- testSpawnPositions ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        List<Ghost> ghosts = mgr.ghosts();
        check("ghost 0 at (5,1)", ghosts.get(0).tileCol() == 5 && ghosts.get(0).tileRow() == 1);
        check("ghost 1 at (8,1)", ghosts.get(1).tileCol() == 8 && ghosts.get(1).tileRow() == 1);
        check("ghost 2 at (11,1)", ghosts.get(2).tileCol() == 11 && ghosts.get(2).tileRow() == 1);
    }

    /** One of each behavior: HUNTER, AMBUSHER, PATROLLER. */
    static void testSpawnBehaviors() {
        System.out.println("--- testSpawnBehaviors ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        List<Ghost> ghosts = mgr.ghosts();
        check("ghost 0 is HUNTER", ghosts.get(0).behavior() == Ghost.Behavior.HUNTER);
        check("ghost 1 is AMBUSHER", ghosts.get(1).behavior() == Ghost.Behavior.AMBUSHER);
        check("ghost 2 is PATROLLER", ghosts.get(2).behavior() == Ghost.Behavior.PATROLLER);
    }

    /** Distinct colors: red, pink, cyan. */
    static void testSpawnColors() {
        System.out.println("--- testSpawnColors ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        List<Ghost> ghosts = mgr.ghosts();
        check("ghost 0 is red", ghosts.get(0).color().getRed() > 200
                && ghosts.get(0).color().getGreen() < 50
                && ghosts.get(0).color().getBlue() < 50);
        check("ghost 1 is pink", ghosts.get(1).color().getRed() > 200
                && ghosts.get(1).color().getGreen() > 150
                && ghosts.get(1).color().getBlue() > 200);
        check("ghost 2 is cyan", ghosts.get(2).color().getRed() < 50
                && ghosts.get(2).color().getGreen() > 200
                && ghosts.get(2).color().getBlue() > 200);
    }

    /** All ghosts at 2.5 tiles/s (spec §13.1). */
    static void testSpawnSpeed() {
        System.out.println("--- testSpawnSpeed ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        for (Ghost g : mgr.ghosts()) {
            check("ghost " + g.id() + " speed == 2.5", g.speedTiles() == 2.5);
        }
    }

    /** All ghosts alive and moving at spawn. */
    static void testGhostsAlive() {
        System.out.println("--- testGhostsAlive ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        check("isAnyAlive()", mgr.isAnyAlive());
        check("aliveCount == 3", mgr.aliveCount() == 3);
        for (Ghost g : mgr.ghosts()) {
            check("ghost " + g.id() + " alive", g.alive());
            check("ghost " + g.id() + " moving", g.moving());
        }
    }

    /** Ghost pixel position matches tile center at progress 0. */
    static void testGhostPixelPosition() {
        System.out.println("--- testGhostPixelPosition ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        Ghost g = mgr.ghosts().get(0); // at (5,1)
        int originX = 179, originY = 292;
        double expectedX = originX + 5 * 26 + 13; // 179 + 130 + 13 = 322
        double expectedY = originY + 1 * 26 + 13; // 292 + 26 + 13 = 331
        check("pixelX matches tile center", Math.abs(g.pixelX(originX) - expectedX) < 0.01);
        check("pixelY matches tile center", Math.abs(g.pixelY(originY) - expectedY) < 0.01);
    }

    /** GameLogic.reset() spawns 3 fresh ghosts. */
    static void testRestartResetsGhosts() {
        System.out.println("--- testRestartResetsGhosts ---");
        GameLogic logic = new GameLogic();
        logic.handleStart();
        check("3 ghosts after start", logic.ghosts().ghosts().size() == 3);

        logic.handleRestart();
        check("state is TITLE after restart", logic.state() == GameState.TITLE);
        check("3 ghosts after restart", logic.ghosts().ghosts().size() == 3);
        check("all alive after restart", logic.ghosts().aliveCount() == 3);
    }
}
