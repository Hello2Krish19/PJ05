import game.Direction;
import game.GameLogic;
import game.GameState;
import game.Maze;
import game.pacman.PacMan;

/**
 * Headless verification of commit 3c: pellet placement, collection, counter.
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java tests/PelletTest.java
 *   cd tests && java -cp ..:. PelletTest
 */
public class PelletTest {

    static int passed = 0, failed = 0;

    static void check(String label, boolean cond) {
        if (cond) { passed++; System.out.println("  PASS: " + label); }
        else      { failed++; System.out.println("  FAIL: " + label); }
    }

    public static void main(String[] args) {
        testPelletPlacement();
        testPelletCollection();
        testPelletCounter();
        testAllPelletsTriggersStage2();
        testMazeResetRestoresPellets();
        testRestartResetsPellets();

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    /** 99 floor tiles → 99 pellets at construction. */
    static void testPelletPlacement() {
        System.out.println("--- testPelletPlacement ---");
        Maze maze = new Maze();
        check("totalPelletCount == 99", maze.totalPelletCount() == 99);
        check("pelletCount == 99 (none collected)", maze.pelletCount() == 99);
        check("hasPellet at (8,11) spawn", maze.hasPellet(8, 11));
        check("hasPellet at (8,1) ghost zone", maze.hasPellet(8, 1));
        check("no pellet at wall (0,0)", !maze.hasPellet(0, 0));
        check("no pellet at wall (0,6)", !maze.hasPellet(0, 6));
    }

    /** Moving Pac-Man onto a tile collects the pellet. */
    static void testPelletCollection() {
        System.out.println("--- testPelletCollection ---");
        GameLogic logic = new GameLogic();
        logic.handleStart();
        PacMan pm = logic.pacMan();
        Maze maze = logic.maze();

        // Pac-Man spawns at (8,11). Tick once to collect the spawn pellet.
        logic.tick(0.016);
        check("spawn pellet collected after tick", !maze.hasPellet(8, 11));
        check("hud.pellets == 1", logic.hud().pellets == 1);
    }

    /** Pellet counter increments with each tile entered. */
    static void testPelletCounter() {
        System.out.println("--- testPelletCounter ---");
        GameLogic logic = new GameLogic();
        logic.handleStart();
        logic.ghosts().clear(); // commit 3j: fix speed at base (proximity boost off)
        PacMan pm = logic.pacMan();
        Maze maze = logic.maze();

        int before = logic.hud().pellets;
        int pelletsBefore = maze.pelletCount();

        // Move right from (8,11) → (9,11) → (10,11) → (11,11) → (12,11)
        logic.handleDirection(Direction.RIGHT);
        logic.tick(1.0 / 3.0); // exactly 1 tile at 3 tiles/s
        int after1 = logic.hud().pellets;
        check("pellets increased by 1 after 1 tile right", after1 == before + 1);

        logic.tick(1.0 / 3.0);
        int after2 = logic.hud().pellets;
        check("pellets increased by 2 after 2 tiles right", after2 == before + 2);

        logic.tick(1.0 / 3.0);
        int after3 = logic.hud().pellets;
        check("pellets increased by 3 after 3 tiles right", after3 == before + 3);
    }

    /** Eating all pellets triggers STAGE1 → STAGE2 transition. */
    static void testAllPelletsTriggersStage2() {
        System.out.println("--- testAllPelletsTriggersStage2 ---");
        GameLogic logic = new GameLogic();
        logic.handleStart();
        check("state is STAGE1", logic.state() == GameState.STAGE1);

        // Manually remove all pellets to simulate full collection.
        Maze maze = logic.maze();
        for (int r = 0; r < maze.rows(); r++) {
            for (int c = 0; c < maze.cols(); c++) {
                if (maze.hasPellet(c, r)) maze.removePellet(c, r);
            }
        }
        check("all pellets removed", maze.pelletCount() == 0);

        // Tick to trigger the transition (Pac-Man is at (8,11), no pellet there now,
        // but we need to verify the transition fires. Let's place one pellet at spawn
        // and collect it — that should be the last one.
        // Actually, since we removed ALL, pelletCount is 0 already.
        // The transition fires in tickPellets when a pellet is collected AND count hits 0.
        // So we need one more pellet at Pac-Man's position.
        // Let's redo: reset, remove all but one at spawn.
        GameLogic logic2 = new GameLogic();
        logic2.handleStart();
        Maze maze2 = logic2.maze();
        // Remove all pellets except (8,11)
        for (int r = 0; r < maze2.rows(); r++) {
            for (int c = 0; c < maze2.cols(); c++) {
                if (maze2.hasPellet(c, r) && !(c == 8 && r == 11)) {
                    maze2.removePellet(c, r);
                }
            }
        }
        check("only 1 pellet remains at spawn", maze2.pelletCount() == 1);
        check("state still STAGE1", logic2.state() == GameState.STAGE1);

        logic2.tick(0.016);
        check("state is STAGE2 after last pellet", logic2.state() == GameState.STAGE2);
        check("hud.pellets == 1", logic2.hud().pellets == 1);
    }

    /** Maze.reset() restores all pellets. */
    static void testMazeResetRestoresPellets() {
        System.out.println("--- testMazeResetRestoresPellets ---");
        Maze maze = new Maze();
        maze.removePellet(8, 11);
        maze.removePellet(1, 1);
        check("2 pellets removed", maze.pelletCount() == 97);

        maze.reset();
        check("reset restores all 99 pellets", maze.pelletCount() == 99);
        check("hasPellet at (8,11) after reset", maze.hasPellet(8, 11));
        check("hasPellet at (1,1) after reset", maze.hasPellet(1, 1));
    }

    /** Full game restart resets pellet state. */
    static void testRestartResetsPellets() {
        System.out.println("--- testRestartResetsPellets ---");
        GameLogic logic = new GameLogic();
        logic.handleStart();
        logic.ghosts().clear(); // commit 3j: fix speed at base (proximity boost off)
        logic.handleDirection(Direction.RIGHT);
        logic.tick(1.0 / 3.0);
        int pellets = logic.hud().pellets;
        check("some pellets collected before restart", pellets > 0);

        logic.handleRestart();
        check("state is TITLE after restart", logic.state() == GameState.TITLE);
        check("hud.pellets == 0 after restart", logic.hud().pellets == 0);
        check("maze has 99 pellets after restart", logic.maze().pelletCount() == 99);
    }
}
