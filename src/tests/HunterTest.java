import game.Direction;
import game.Maze;
import game.Point;
import game.ghosts.Ghost;
import game.ghosts.GhostManager;

import java.awt.Color;

/**
 * Headless verification of commit 3f: Hunter AI.
 *
 * The Hunter (spec §3.3) pursues Pac-Man's current tile via BFS
 * (Maze.pathNextStep, commit 3e). At every tile center the ghost
 * re-plans and heads toward the first step of a shortest path, which
 * guarantees convergence in exactly the optimal number of tiles and
 * immunity to dead-end traps (a Manhattan-greedy "continue straight"
 * rule wanders into dead-end pockets — this test proves it doesn't).
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java game/ghosts/*.java tests/HunterTest.java
 *   cd tests && java -cp ..:. HunterTest
 */
public class HunterTest {

    static int passed = 0, failed = 0;
    static final double DT = 1.0 / 60.0;
    static final int MAX_TICKS = 5000;

    static void check(String label, boolean cond) {
        if (cond) { passed++; System.out.println("  PASS: " + label); }
        else      { failed++; System.out.println("  FAIL: " + label); }
    }

    /** Independent BFS distance over floor tiles (-1 if unreachable). */
    static int bfsDistance(Maze maze, Point a, Point b) {
        if (!maze.isFloor(a.col, a.row) || !maze.isFloor(b.col, b.row)) return -1;
        int[][] dist = new int[maze.rows()][maze.cols()];
        for (int[] row : dist) java.util.Arrays.fill(row, -1);
        java.util.ArrayDeque<Point> q = new java.util.ArrayDeque<>();
        dist[a.row][a.col] = 0;
        q.add(a);
        int[][] deltas = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        while (!q.isEmpty()) {
            Point cur = q.poll();
            for (int[] d : deltas) {
                int nc = cur.col + d[0], nr = cur.row + d[1];
                if (maze.inBounds(nc, nr) && maze.isFloor(nc, nr) && dist[nr][nc] == -1) {
                    dist[nr][nc] = dist[cur.row][cur.col] + 1;
                    q.add(new Point(nc, nr));
                }
            }
        }
        return dist[b.row][b.col];
    }

    /**
     * Build a fresh manager with a single Hunter at (col,row) and run
     * updateAll until the hunter sits on (pacCol,pacRow). Returns the
     * number of tiles the hunter crossed (via observed tile-center
     * changes), or -1 on timeout.
     */
    static int runToTarget(Maze maze, int ghCol, int ghRow, int pacCol, int pacRow) {
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, ghCol, ghRow, Color.RED, Ghost.Behavior.HUNTER, 2.5);
        Ghost h = mgr.ghosts().get(0);
        int tilesCrossed = 0;
        Point last = new Point(h.tileCol(), h.tileRow());
        for (int i = 0; i < MAX_TICKS; i++) {
            mgr.updateAll(DT, maze, pacCol, pacRow, Direction.DOWN);
            if (!new Point(h.tileCol(), h.tileRow()).equals(last)) {
                tilesCrossed++;
                last = new Point(h.tileCol(), h.tileRow());
            }
            if (h.tileCol() == pacCol && h.tileRow() == pacRow) return tilesCrossed;
        }
        return -1;
    }

    public static void main(String[] args) {
        Maze maze = new Maze();

        testHunterStartsMoving(maze);
        testHunterFirstStepLegal(maze);
        testHunterConvergesOptimally(maze);
        testHunterFromDeadEndCorner(maze);
        testHunterTracksMovingPacMan(maze);
        testHunterHoldsOnTarget(maze);
        testNonHuntersUnaffected(maze);
        testSpawnRejectsWall(maze);

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    /** A freshly spawned hunter begins moving on the first tick. */
    static void testHunterStartsMoving(Maze maze) {
        System.out.println("--- testHunterStartsMoving ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 8, 1, Color.RED, Ghost.Behavior.HUNTER, 2.5);
        Ghost h = mgr.ghosts().get(0);
        mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("facing set after first tick", h.facing() != null);
        check("progress advanced", h.progress() > 0);
    }

    /** From (8,1) toward (8,11): (8,2) is a wall, so the first step must
     *  be lateral (LEFT to (7,1) or RIGHT to (9,1)) — a legal floor tile. */
    static void testHunterFirstStepLegal(Maze maze) {
        System.out.println("--- testHunterFirstStepLegal ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 8, 1, Color.RED, Ghost.Behavior.HUNTER, 2.5);
        Ghost h = mgr.ghosts().get(0);
        mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("facing is LEFT or RIGHT (wall below)",
                h.facing() == Direction.LEFT || h.facing() == Direction.RIGHT);
        int nc = h.tileCol() + (h.facing() == Direction.LEFT ? -1
                           : h.facing() == Direction.RIGHT ? 1 : 0);
        check("step tile is floor", maze.isFloor(nc, 1));
    }

    /**
     * For a spread of spawn/target pairs, the hunter must reach the target
     * in exactly the BFS-optimal number of tile crossings (no overshoot,
     * no detours, no dead-end stalls).
     */
    static void testHunterConvergesOptimally(Maze maze) {
        System.out.println("--- testHunterConvergesOptimally ---");
        int[][] pairs = {
            {8, 1, 8, 11},   // spawn -> pac spawn (down, walled below -> lateral)
            {5, 1, 1, 11},   // long diagonal
            {11, 1, 15, 11}, // right side
            {1, 1, 15, 11},  // full-maze traverse
            {15, 11, 1, 11}, // bottom corridor leftward
            {7, 11, 7, 1},   // straight up a vertical corridor
            {3, 9, 11, 6},   // mid-maze
        };
        for (int[] p : pairs) {
            int expect = bfsDistance(maze, new Point(p[0], p[1]), new Point(p[2], p[3]));
            int got = runToTarget(maze, p[0], p[1], p[2], p[3]);
            check("hunter (" + p[0] + "," + p[1] + ")->(" + p[2] + "," + p[3] + ") "
                    + "crosses optimal " + expect + " tiles (got " + got + ")",
                    got == expect);
        }
    }

    /** Hunter spawned at corner (1,11) facing LEFT (into the border wall)
     *  must flip and still reach Pac-Man at (15,11) optimally. */
    static void testHunterFromDeadEndCorner(Maze maze) {
        System.out.println("--- testHunterFromDeadEndCorner ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 1, 11, Color.RED, Ghost.Behavior.HUNTER, 2.5);
        mgr.ghosts().get(0).setFacing(Direction.LEFT); // invalid heading (wall at (0,11))
        int expect = bfsDistance(maze, new Point(1, 11), new Point(15, 11));
        int got = runToTarget(maze, 1, 11, 15, 11);
        check("recovers from wall-facing heading, optimal " + expect + " tiles (got " + got + ")",
                got == expect);
    }

    /** Pac-Man walks right along row 11 from (4,11) to (12,11), then stops.
     *  The hunter (2.5 t/s, slower than Pac-Man's 3.0) must still catch
     *  up and land on the final tile. */
    static void testHunterTracksMovingPacMan(Maze maze) {
        System.out.println("--- testHunterTracksMovingPacMan ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 5, 1, Color.RED, Ghost.Behavior.HUNTER, 2.5);
        Ghost h = mgr.ghosts().get(0);
        // Pac-Man: starts at (4,11), moves RIGHT at 2.0 t/s (slower than hunter)
        int pacCol = 4, pacRow = 11;
        double pacProg = 0.0;
        double pacSpeed = 2.0;
        for (int i = 0; i < MAX_TICKS; i++) {
            // advance pac-man
            pacProg += pacSpeed * DT;
            while (pacProg >= 1.0 && pacCol < 12) { pacCol++; pacProg -= 1.0; }
            if (pacCol >= 12) pacProg = 0.0; // stopped at (12,11)
            mgr.updateAll(DT, maze, pacCol, pacRow, Direction.RIGHT);
            if (h.tileCol() == pacCol && h.tileRow() == pacRow && pacCol == 12) break;
        }
        check("hunter catches Pac-Man stopped at (12,11)",
                h.tileCol() == 12 && h.tileRow() == 11);
    }

    /** Once on the target tile, the hunter holds position (no drift). */
    static void testHunterHoldsOnTarget(Maze maze) {
        System.out.println("--- testHunterHoldsOnTarget ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 5, 1, Color.RED, Ghost.Behavior.HUNTER, 2.5);
        Ghost h = mgr.ghosts().get(0);
        // walk to target (5,1) is trivially the target here
        for (int i = 0; i < 60; i++) mgr.updateAll(DT, maze, 5, 1, Direction.DOWN);
        h.setFacing(null); h.setProgress(0.0); // exactly at center
        for (int i = 0; i < 120; i++) mgr.updateAll(DT, maze, 5, 1, Direction.DOWN);
        check("stays on target tile", h.tileCol() == 5 && h.tileRow() == 1);
        check("progress stays 0 (no drift)", h.progress() == 0.0);
        check("facing null (idle on target)", h.facing() == null);
    }

    /** In commit 3h all three Stage 1 ghosts move (Hunter 3f, Ambusher 3g, Patroller 3h). */
    static void testNonHuntersUnaffected(Maze maze) {
        System.out.println("--- testNonHuntersUnaffected ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        Ghost amb = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.AMBUSHER));
        Ghost pat = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.PATROLLER));
        for (int i = 0; i < 300; i++) mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("ambusher moved off (8,1) (commit 3g AI active)",
                amb.tileCol() != 8 || amb.tileRow() != 1 || amb.progress() > 0);
        check("patroller moved off (11,1) (commit 3h AI active)",
                pat.tileCol() != 11 || pat.tileRow() != 1 || pat.progress() > 0);
        Ghost hun = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.HUNTER));
        check("hunter moved off (5,1)", hun.tileCol() != 5 || hun.tileRow() != 1 || hun.progress() > 0);
    }

    /** spawn() rejects wall tiles. */
    static void testSpawnRejectsWall(Maze maze) {
        System.out.println("--- testSpawnRejectsWall ---");
        GhostManager mgr = new GhostManager();
        mgr.updateAll(0.0, maze, 8, 11, Direction.DOWN); // bind mazeRef
        boolean threw = false;
        try {
            mgr.spawn(9, 2, 2, Color.RED, Ghost.Behavior.HUNTER, 2.5);
        } catch (IllegalArgumentException e) { threw = true; }
        check("spawn on wall throws", threw);
        check("ghost list unchanged after rejected spawn", mgr.ghosts().isEmpty());
    }
}
