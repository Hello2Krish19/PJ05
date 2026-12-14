import game.Direction;
import game.Maze;
import game.Point;
import game.ghosts.Ghost;
import game.ghosts.GhostManager;

import java.awt.Color;

/**
 * Headless verification of the Stage 2 flee behavior (spec §4.4.2):
 * after activation, all nine ghosts run AWAY from Pac-Man — each heads
 * toward the tile farthest from him (BFS distance, recomputed each tick).
 * Stage 1 ghosts (fleeing=false, the default) keep chasing.
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java game/ghosts/*.java tests/FleeTest.java
 *   java FleeTest
 */
public class FleeTest {

    static int passed = 0, failed = 0;
    static final double DT = 1.0 / 60.0;
    static final int MAX_TICKS = 4000;

    static void check(String label, boolean cond) {
        if (cond) { passed++; System.out.println("  PASS: " + label); }
        else      { failed++; System.out.println("  FAIL: " + label); }
    }

    /** Pixel-center x of a tile. */
    static double px(int col) { return col * Maze.TILE + Maze.TILE / 2.0; }
    /** Pixel-center y of a tile. */
    static double py(int row) { return row * Maze.TILE + Maze.TILE / 2.0; }

    /** Max BFS distance from pac over all floor tiles. */
    static int maxDist(Maze maze, Point pac) {
        int[][] dist = GhostManager.bfsDistFrom(maze, pac);
        int max = -1;
        for (Point t : maze.floorTiles()) {
            if (dist[t.row][t.col] > max) max = dist[t.row][t.col];
        }
        return max;
    }

    /** BFS distance from pac to the ghost's current tile. */
    static int dist(Maze maze, Point pac, Ghost g) {
        return GhostManager.bfsDistFrom(maze, pac)[g.tileRow()][g.tileCol()];
    }

    /** Pixel distance between pac's tile center and the ghost. */
    static double pixelDist(Point pac, Ghost g) {
        return Math.hypot(g.pixelX(0) - px(pac.col), g.pixelY(0) - py(pac.row));
    }

    public static void main(String[] args) {
        testFarthestTileSane();
        testGhostFleesToFarTile();
        testAllNineFlee();
        testFleeTargetRecomputesWhenPacMoves();
        testStage1GhostsStillChase();

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    /** farthestFloorTile returns a real floor tile at the max distance. */
    static void testFarthestTileSane() {
        System.out.println("--- testFarthestTileSane ---");
        Maze maze = new Maze();

        Point pac = new Point(8, 11);
        int[][] dist = GhostManager.bfsDistFrom(maze, pac);
        int maxD = -1;
        for (Point t : maze.floorTiles()) maxD = Math.max(maxD, dist[t.row][t.col]);

        Point far = GhostManager.farthestFloorTile(maze, pac, dist);
        check("farthest tile found", far != null);
        check("farthest tile is not Pac-Man's tile", far != null && !far.equals(pac));
        check("farthest tile at max distance", far != null && dist[far.row][far.col] == maxD);
        check("max distance from (8,11) is substantial (>= 15)", maxD >= 15);

        Point pac2 = new Point(1, 1);
        int[][] d2 = GhostManager.bfsDistFrom(maze, pac2);
        Point far2 = GhostManager.farthestFloorTile(maze, pac2, d2);
        check("from top-left corner, farthest is on bottom row",
                far2 != null && far2.row == 11);

        Point wallPac = new Point(0, 0);
        check("pac on wall -> farthest is null",
                GhostManager.farthestFloorTile(maze, wallPac,
                        GhostManager.bfsDistFrom(maze, wallPac)) == null);
    }

    /** A single fleeing ghost runs to a farthest tile, never retreating. */
    static void testGhostFleesToFarTile() {
        System.out.println("--- testGhostFleesToFarTile ---");
        Maze maze = new Maze();
        Point pac = new Point(8, 11);
        int maxD = maxDist(maze, pac);

        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 9, 11, Color.RED, Ghost.Behavior.HUNTER, 1.5);
        Ghost g = mgr.ghosts().get(0);
        g.setFleeing(true);
        int d0 = dist(maze, pac, g);
        check("ghost starts close to Pac-Man (d <= 2)", d0 <= 2);

        int runningMax = d0;
        boolean noMajorRetreat = true;
        boolean reached = false;
        for (int i = 0; i < MAX_TICKS; i++) {
            mgr.updateAll(DT, maze, pac.col, pac.row, Direction.DOWN, px(pac.col), py(pac.row));
            int d = dist(maze, pac, g);
            if (d < runningMax - 2) noMajorRetreat = false;
            if (d > runningMax) runningMax = d;
            if (d == maxD) { reached = true; break; }
        }
        check("ghost reaches a farthest tile", reached);
        check("no major retreat during flee", noMajorRetreat);
        check("ghost moved away (d increased)", runningMax > d0);
    }

    /** All nine Stage 2 ghosts, once activated, flee to farthest tiles. */
    static void testAllNineFlee() {
        System.out.println("--- testAllNineFlee ---");
        Maze maze = new Maze();
        Point pac = new Point(8, 1);
        int maxD = maxDist(maze, pac);

        GhostManager mgr = new GhostManager();
        mgr.spawnStage2Ghosts(maze);
        // Simulate first-kill activation + flee mode.
        for (Ghost g : mgr.ghosts()) {
            g.setFleeing(true);
            g.setMoving(true);
        }

        int[] dist0 = new int[9];
        for (int k = 0; k < 9; k++) dist0[k] = dist(maze, pac, mgr.ghosts().get(k));

        boolean[] done = new boolean[9];
        boolean allReached = false;
        for (int i = 0; i < MAX_TICKS; i++) {
            mgr.updateAll(DT, maze, pac.col, pac.row, Direction.DOWN, px(pac.col), py(pac.row));
            allReached = true;
            for (int k = 0; k < 9; k++) {
                if (done[k]) continue;
                Ghost g = mgr.ghosts().get(k);
                if (dist(maze, pac, g) == maxD) {
                    done[k] = true;
                } else {
                    allReached = false;
                }
            }
            if (allReached) break;
        }
        check("all 9 ghosts reach a farthest tile", allReached);
        boolean noneCloser = true;
        for (int k = 0; k < 9; k++) {
            if (dist(maze, pac, mgr.ghosts().get(k)) < dist0[k]) noneCloser = false;
        }
        check("no ghost ends closer than it started", noneCloser);
    }

    /** When Pac-Man teleports onto a cornered ghost, it flees the new threat. */
    static void testFleeTargetRecomputesWhenPacMoves() {
        System.out.println("--- testFleeTargetRecomputesWhenPacMoves ---");
        Maze maze = new Maze();
        Point pac = new Point(8, 11);
        int maxD = maxDist(maze, pac);

        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 9, 11, Color.RED, Ghost.Behavior.HUNTER, 1.5);
        Ghost g = mgr.ghosts().get(0);
        g.setFleeing(true);

        boolean cornered = false;
        for (int i = 0; i < MAX_TICKS; i++) {
            mgr.updateAll(DT, maze, pac.col, pac.row, Direction.DOWN, px(pac.col), py(pac.row));
            if (dist(maze, pac, g) == maxD) { cornered = true; break; }
        }
        check("ghost reached a farthest tile before teleport", cornered);

        // Teleport Pac-Man onto the ghost's tile (new threat, same location).
        Point pac2 = new Point(g.tileCol(), g.tileRow());
        for (int i = 0; i < 60; i++) { // 1 second
            mgr.updateAll(DT, maze, pac2.col, pac2.row, Direction.DOWN, px(pac2.col), py(pac2.row));
        }
        check("ghost flees the new threat (> 10 px away after 1 s)",
                pixelDist(pac2, g) > 10.0);
    }

    /** Regression: Stage 1 ghosts (fleeing=false default) still chase. */
    static void testStage1GhostsStillChase() {
        System.out.println("--- testStage1GhostsStillChase ---");
        Maze maze = new Maze();
        Point pac = new Point(8, 11);

        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        Ghost h = mgr.ghosts().get(0); // Hunter at (5,1)
        check("stage 1 ghost is not fleeing", !h.fleeing());

        boolean caught = false;
        for (int i = 0; i < MAX_TICKS; i++) {
            mgr.updateAll(DT, maze, pac.col, pac.row, Direction.DOWN, px(pac.col), py(pac.row));
            if (h.tileCol() == pac.col && h.tileRow() == pac.row) { caught = true; break; }
        }
        check("stage 1 hunter still reaches Pac-Man", caught);
    }
}
