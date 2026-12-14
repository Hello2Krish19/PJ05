import game.Direction;
import game.GameLogic;
import game.GameState;
import game.pacman.PacMan;

/**
 * Focused regression test for the W/S vertical-movement cornering fix.
 *
 * The spawn tile (8,11) is flanked by walls at (8,10) above and (8,12) below,
 * so W/S correctly do nothing from spawn. Vertical movement is only possible
 * through the corridor columns 3, 7, 11, 15.
 *
 * The realistic interaction: the player presses a horizontal direction, then
 * (while still approaching the corridor) presses UP/DOWN. The in-loop
 * cornering in GameLogic.tickPacMan should turn Pac-Man at the corridor tile
 * center.
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java tests/VerticalMoveTest.java
 *   cd tests && java -cp ..:. VerticalMoveTest
 */
public class VerticalMoveTest {

    static int passed = 0, failed = 0;

    static void check(String label, boolean cond) {
        if (cond) { passed++; System.out.println("  PASS: " + label); }
        else      { failed++; System.out.println("  FAIL: " + label); }
    }

    /** Helper: tick at a fixed 1/60s so behavior is deterministic. */
    static void tick(GameLogic gl, double seconds) {
        double dt = 1.0 / 60.0;
        int steps = (int) (seconds / dt);
        for (int i = 0; i < steps; i++) gl.tick(dt);
    }

    public static void main(String[] args) {
        System.out.println("--- testWfromSpawnBlockedByWall ---");
        {
            GameLogic gl = new GameLogic();
            gl.handleStart(); // -> STAGE1, spawn (8,11)
            gl.ghosts().clear(); // commit 3i: isolate movement from ghost death
            gl.handleDirection(Direction.UP);
            tick(gl, 1.0);
            check("W from spawn (8,11): row stays 11 (wall above)",
                    gl.pacMan().tileRow() == 11);
            check("W from spawn: facing is null (blocked)",
                    gl.pacMan().facing() == null);
        }

        System.out.println("\n--- testApproachCol11ThenCornerUp ---");
        {
            GameLogic gl = new GameLogic();
            gl.handleStart();
            gl.ghosts().clear(); // commit 3i: isolate movement from ghost death
            // Move RIGHT and buffer UP while approaching col 11 (corridor).
            gl.handleDirection(Direction.RIGHT);
            gl.handleDirection(Direction.UP); // buffer: turn at next open center
            tick(gl, 1.8); // reach col 11 (~1.0s), then climb up the corridor (~0.8s)
            int rowAfter = gl.pacMan().tileRow();
            check("after approaching col 11 with UP buffered, moved up (row<11)",
                    rowAfter < 11);
        }

        System.out.println("\n--- testApproachCol7ThenCornerUp ---");
        {
            GameLogic gl = new GameLogic();
            gl.handleStart();
            gl.ghosts().clear(); // commit 3i: isolate movement from ghost death
            // Move LEFT and buffer UP while approaching col 7 (corridor).
            gl.handleDirection(Direction.LEFT);
            gl.handleDirection(Direction.UP);
            tick(gl, 1.0);
            int rowAfter = gl.pacMan().tileRow();
            check("after approaching col 7 with UP buffered, moved up (row<11)",
                    rowAfter < 11);
        }

        System.out.println("\n--- testApproachCol11ThenCornerDown ---");
        {
            GameLogic gl = new GameLogic();
            gl.handleStart();
            gl.ghosts().clear(); // commit 3i: isolate movement from ghost death
            // First climb up col 11, then come back DOWN.
            gl.handleDirection(Direction.RIGHT);
            gl.handleDirection(Direction.UP);
            tick(gl, 1.8); // approach col 11 + climb up a few rows
            int rowUp = gl.pacMan().tileRow();
            check("climbed up (row<11)", rowUp < 11);
            gl.handleDirection(Direction.DOWN); // reverse / go down
            tick(gl, 1.0);
            int rowDown = gl.pacMan().tileRow();
            check("moved back down (row increased)", rowDown > rowUp);
        }

        System.out.println("\n--- testVerticalTravelAlongCorridor ---");
        {
            GameLogic gl = new GameLogic();
            gl.handleStart();
            gl.ghosts().clear(); // commit 3i: isolate movement from ghost death
            // Reach col 11, go up, then travel several rows up the corridor.
            gl.handleDirection(Direction.RIGHT);
            gl.handleDirection(Direction.UP);
            tick(gl, 1.0);
            int r1 = gl.pacMan().tileRow();
            gl.handleDirection(Direction.UP);
            tick(gl, 2.0); // 2s * 3 tiles/s = 6 more tiles up
            int r2 = gl.pacMan().tileRow();
            check("continued up the corridor (row decreased further)",
                    r2 < r1);
            check("col stays on the corridor (11)", gl.pacMan().tileCol() == 11);
        }

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }
}
