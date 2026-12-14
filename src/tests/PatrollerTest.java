import game.Direction;
import game.Maze;
import game.Point;
import game.ghosts.Ghost;
import game.ghosts.GhostManager;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

/**
 * Headless verification of commit 3h: Patroller AI.
 *
 * The Patroller (spec §3.3) does not target Pac-Man. At each tile
 * center it gathers the non-wall neighbor directions, excludes a
 * reversal when alternatives exist, and picks one at random.
 *
 * The reversal-exclusion rule is the deterministic part of the AI and
 * is verified with setups where it is the only valid option:
 *   - (8,11) reached moving LEFT: options {LEFT, RIGHT} -> RIGHT is
 *     the reversal, so the patroller MUST continue LEFT.
 *   - (1,1) reached moving LEFT: options {RIGHT} only (border
 *     dead end), so the patroller MUST reverse (no alternatives).
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java game/ghosts/*.java tests/PatrollerTest.java
 *   cd tests && java -cp ..:. PatrollerTest
 */
public class PatrollerTest {

    static int passed = 0, failed = 0;
    static final double DT = 1.0 / 60.0;

    static void check(String label, boolean cond) {
        if (cond) { passed++; System.out.println("  PASS: " + label); }
        else      { failed++; System.out.println("  FAIL: " + label); }
    }

    public static void main(String[] args) {
        Maze maze = new Maze();

        testPatrollerStartsMoving(maze);
        testPatrollerFirstStepLegal(maze);
        testPatrollerNoReversalWhenAlternatives(maze);
        testPatrollerReversesInDeadEnd(maze);
        testPatrollerWandersAndStaysOnFloor(maze);
        testAllThreeGhostsMove(maze);

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    /** A freshly spawned patroller begins moving on the first tick. */
    static void testPatrollerStartsMoving(Maze maze) {
        System.out.println("--- testPatrollerStartsMoving ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 8, 1, Color.CYAN, Ghost.Behavior.PATROLLER, 2.5);
        Ghost p = mgr.ghosts().get(0);
        mgr.updateAll(DT, maze, 8, 11, Direction.RIGHT);
        check("facing set after first tick", p.facing() != null);
        check("progress advanced", p.progress() > 0);
    }

    /** From (8,1) the tiles above and below are walls — the first step
     *  must be lateral (LEFT to (7,1) or RIGHT to (9,1)), a legal floor tile. */
    static void testPatrollerFirstStepLegal(Maze maze) {
        System.out.println("--- testPatrollerFirstStepLegal ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 8, 1, Color.CYAN, Ghost.Behavior.PATROLLER, 2.5);
        Ghost p = mgr.ghosts().get(0);
        mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("facing is LEFT or RIGHT (walls above/below)",
                p.facing() == Direction.LEFT || p.facing() == Direction.RIGHT);
        int nc = p.tileCol() + (p.facing() == Direction.LEFT ? -1
                           : p.facing() == Direction.RIGHT ? 1 : 0);
        check("step tile is floor", maze.isFloor(nc, 1));
    }

    /**
     * Reversal-when-alternatives-exist rule, deterministic case.
     *
     * (8,11) has exactly two valid directions: LEFT and RIGHT (walls
     * above and below). The patroller arrives moving LEFT (spawned at
     * (9,11), facing LEFT). RIGHT is the reversal of the arrival
     * direction, so it must be excluded — the patroller is forced to
     * continue LEFT. Without the rule it would turn around with 50%
     * probability.
     */
    static void testPatrollerNoReversalWhenAlternatives(Maze maze) {
        System.out.println("--- testPatrollerNoReversalWhenAlternatives ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 9, 11, Color.CYAN, Ghost.Behavior.PATROLLER, 2.5);
        Ghost p = mgr.ghosts().get(0);
        p.setFacing(Direction.LEFT);
        p.setProgress(0.0); // exactly at center, heading LEFT
        // 30 ticks at 2.5 tiles/s = 1.25 tiles: crosses to (8,11),
        // then 0.25 tiles into the next tile.
        for (int i = 0; i < 30; i++) mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("arrived at (8,11)", p.tileCol() == 8 && p.tileRow() == 11);
        check("continues LEFT (reversal RIGHT excluded)", p.facing() == Direction.LEFT);
    }

    /**
     * In a dead end (only one valid direction) the patroller must
     * reverse — there is no alternative.
     *
     * (1,1) is a border corner: the only valid direction is RIGHT.
     * The patroller arrives moving LEFT (spawned at (2,1), facing
     * LEFT). Reversal is the only option, so it must take RIGHT.
     */
    static void testPatrollerReversesInDeadEnd(Maze maze) {
        System.out.println("--- testPatrollerReversesInDeadEnd ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 2, 1, Color.CYAN, Ghost.Behavior.PATROLLER, 2.5);
        Ghost p = mgr.ghosts().get(0);
        p.setFacing(Direction.LEFT);
        p.setProgress(0.0);
        // 30 ticks = 1.25 tiles: crosses to (1,1), then 0.25 into next.
        for (int i = 0; i < 30; i++) mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("arrived at (1,1)", p.tileCol() == 1 && p.tileRow() == 1);
        check("reverses to RIGHT (only option)", p.facing() == Direction.RIGHT);
    }

    /** Over a long run the patroller visits several tiles, all floor. */
    static void testPatrollerWandersAndStaysOnFloor(Maze maze) {
        System.out.println("--- testPatrollerWandersAndStaysOnFloor ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 8, 1, Color.CYAN, Ghost.Behavior.PATROLLER, 2.5);
        Ghost p = mgr.ghosts().get(0);
        Set<Point> visited = new HashSet<>();
        boolean allFloor = true;
        for (int i = 0; i < 1500; i++) {
            mgr.updateAll(DT, maze, 8, 11, Direction.RIGHT);
            Point cur = new Point(p.tileCol(), p.tileRow());
            visited.add(cur);
            if (!maze.isFloor(cur.col, cur.row)) allFloor = false;
        }
        check("patroller wandered (visited >= 3 distinct tiles)", visited.size() >= 3);
        check("every visited tile is floor", allFloor);
    }

    /** In commit 3h all three Stage 1 ghosts move (no static placeholder). */
    static void testAllThreeGhostsMove(Maze maze) {
        System.out.println("--- testAllThreeGhostsMove ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        Ghost hun = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.HUNTER));
        Ghost amb = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.AMBUSHER));
        Ghost pat = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.PATROLLER));
        for (int i = 0; i < 300; i++) mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("hunter moved off (5,1)", hun.tileCol() != 5 || hun.tileRow() != 1 || hun.progress() > 0);
        check("ambusher moved off (8,1)", amb.tileCol() != 8 || amb.tileRow() != 1 || amb.progress() > 0);
        check("patroller moved off (11,1)", pat.tileCol() != 11 || pat.tileRow() != 1 || pat.progress() > 0);
    }
}
