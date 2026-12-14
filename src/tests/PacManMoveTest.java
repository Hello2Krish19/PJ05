import game.Direction;
import game.GameLogic;
import game.GameState;
import game.pacman.PacMan;

/**
 * Headless verification of commit 3a: PacMan smooth movement.
 * Run: javac Main.java ui/*.java game/*.java game/pacman/*.java tests/PacManMoveTest.java
 *      java -cp src tests.PacManMoveTest
 */
public class PacManMoveTest {

    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) {
        testSpawnPosition();
        testMoveRight();
        testMoveLeft();
        testBlockedByWall();
        testReversal();
        testCornering();
        testStopAtWall();

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    static GameLogic newStage1() {
        GameLogic logic = new GameLogic();
        logic.handleStart(); // TITLE -> STAGE1
        logic.ghosts().clear(); // commit 3i: isolate movement from ghost death/fear
        return logic;
    }

    /** Simulate a fixed number of ticks at 1/60s. */
    static void run(GameLogic logic, int ticks) {
        double dt = 1.0 / 60.0;
        for (int i = 0; i < ticks; i++) {
            logic.tick(dt);
        }
    }

    static void check(String name, boolean condition, String detail) {
        if (condition) {
            System.out.println("  PASS: " + name);
            passed++;
        } else {
            System.out.println("  FAIL: " + name + " — " + detail);
            failed++;
        }
    }

    static void testSpawnPosition() {
        System.out.println("\n--- testSpawnPosition ---");
        GameLogic logic = newStage1();
        PacMan pm = logic.pacMan();
        check("spawns at (8,11)", pm.tileCol() == 8 && pm.tileRow() == 11,
                "got (" + pm.tileCol() + "," + pm.tileRow() + ")");
        check("progress is 0", pm.progress() < 0.001, "got " + pm.progress());
        check("facing is null", pm.facing() == null, "got " + pm.facing());
    }

    static void testMoveRight() {
        System.out.println("\n--- testMoveRight ---");
        GameLogic logic = newStage1();
        logic.handleDirection(Direction.RIGHT);
        // At 3 tiles/sec, 1 second = 3 tiles. From col 8 -> col 11
        run(logic, 60);
        PacMan pm = logic.pacMan();
        check("after 1s right, at col 11", pm.tileCol() == 11,
                "got col=" + pm.tileCol() + " progress=" + String.format("%.3f", pm.progress()));
    }

    static void testMoveLeft() {
        System.out.println("\n--- testMoveLeft ---");
        GameLogic logic = newStage1();
        logic.handleDirection(Direction.LEFT);
        // From col 8, going left: 7 tiles to col 1 (wall at col 0)
        // At 3 tiles/sec: 7/3 ≈ 2.33s = ~140 ticks
        run(logic, 140);
        PacMan pm = logic.pacMan();
        check("after ~2.33s left, at col 1", pm.tileCol() == 1,
                "got col=" + pm.tileCol() + " progress=" + String.format("%.3f", pm.progress()));
    }

    static void testBlockedByWall() {
        System.out.println("\n--- testBlockedByWall ---");
        GameLogic logic = newStage1();
        logic.handleDirection(Direction.LEFT);
        // Run long enough to hit the wall at col 0 (7 tiles from col 8)
        run(logic, 300); // 5 seconds — well past the wall
        PacMan pm = logic.pacMan();
        check("stopped at col 1 (not col 0)", pm.tileCol() == 1,
                "got col=" + pm.tileCol() + " facing=" + pm.facing());
        check("facing is null after wall stop", pm.facing() == null,
                "got " + pm.facing());
    }

    static void testReversal() {
        System.out.println("\n--- testReversal ---");
        GameLogic logic = newStage1();
        logic.handleDirection(Direction.RIGHT);
        run(logic, 30); // 0.5s — Pac-Man is at col 9, progress ~0.5
        PacMan pm = logic.pacMan();
        int colBefore = pm.tileCol();
        double progBefore = pm.progress();
        check("mid-move: col=9, progress~0.5", colBefore == 9 && Math.abs(progBefore - 0.5) < 0.15,
                "col=" + colBefore + " prog=" + String.format("%.3f", progBefore));

        // Now reverse LEFT
        logic.handleDirection(Direction.LEFT);
        run(logic, 1); // one tick to process reversal
        PacMan pm2 = logic.pacMan();
        check("after reversal: facing LEFT", pm2.facing() == Direction.LEFT,
                "got " + pm2.facing());
        // Position should be continuous (no teleport)
        // Before reversal: moving right from (9, 11), progress ~0.5
        // After reversal: moving left from (10, 11), progress ~0.5
        // (tile advanced to the one we were heading toward)
        check("reversal remapped tile", pm2.tileCol() == 10,
                "got col=" + pm2.tileCol() + " prog=" + String.format("%.3f", pm2.progress()));
    }

    static void testCornering() {
        System.out.println("\n--- testCornering ---");
        GameLogic logic = newStage1();
        // Move up from (8,11): row 11 -> row 9 (2 tiles, row 10 is wall)
        // Actually row 10 is "###.###.###.###.#" — col 8 is wall at row 10.
        // So from (8,11) going UP: row 11 is open, row 10 col 8 is WALL.
        // Let me check: row 10 = "###.###.###.###.#" → col 8 = '#', so can't go up from (8,11).
        // Instead, move LEFT to col 7, then UP.
        logic.handleDirection(Direction.LEFT);
        run(logic, 20); // ~1 tile left → col 7
        PacMan pm = logic.pacMan();
        check("at col 7", pm.tileCol() == 7,
                "got col=" + pm.tileCol() + " prog=" + String.format("%.3f", pm.progress()));

        // Now press UP (cornering)
        logic.handleDirection(Direction.UP);
        run(logic, 10); // let it settle at tile center and corner
        pm = logic.pacMan();
        // col 7, row 11 → up to row 9 (row 10 col 7 is a gap!)
        check("cornered UP at col 7", pm.facing() == Direction.UP || pm.tileRow() < 11,
                "facing=" + pm.facing() + " row=" + pm.tileRow());
    }

    static void testStopAtWall() {
        System.out.println("\n--- testStopAtWall ---");
        GameLogic logic = newStage1();
        // Move UP from (8,11): row 10 col 8 is wall, so should not move.
        logic.handleDirection(Direction.UP);
        run(logic, 30);
        PacMan pm = logic.pacMan();
        check("blocked by wall above, still at row 11", pm.tileRow() == 11,
                "got row=" + pm.tileRow() + " facing=" + pm.facing());
    }
}
