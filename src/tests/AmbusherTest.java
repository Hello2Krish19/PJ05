import game.Direction;
import game.Maze;
import game.Point;
import game.ghosts.Ghost;
import game.ghosts.GhostManager;

import java.awt.Color;

/**
 * Headless verification of commit 3g: Ambusher AI.
 *
 * The Ambusher (spec §3.3) predicts where Pac-Man <em>will be</em> —
 * his current tile projected AMBUSHER_LOOKAHEAD (3) tiles along his
 * facing, clamped at walls — and BFSes to that predicted tile rather
 * than Pac-Man's present tile. Re-planning at every tile center gives
 * the same optimal-convergence guarantee the Hunter has (commit 3f).
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java game/ghosts/*.java tests/AmbusherTest.java
 *   cd tests && java -cp ..:. AmbusherTest
 */
public class AmbusherTest {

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
     * Run the ambusher until it sits on the predicted tile of
     * stationary Pac-Man (fixed col/row/facing). Returns the number
     * of tiles crossed, or -1 on timeout.
     */
    static int runToPrediction(Maze maze, int ghCol, int ghRow,
                               int pacCol, int pacRow, Direction pacFacing) {
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, ghCol, ghRow, Color.PINK, Ghost.Behavior.AMBUSHER, 2.5);
        Ghost a = mgr.ghosts().get(0);
        Point predicted = GhostManager.predictPacManTile(maze, new Point(pacCol, pacRow), pacFacing);
        int tilesCrossed = 0;
        Point last = new Point(a.tileCol(), a.tileRow());
        for (int i = 0; i < MAX_TICKS; i++) {
            mgr.updateAll(DT, maze, pacCol, pacRow, pacFacing);
            if (!new Point(a.tileCol(), a.tileRow()).equals(last)) {
                tilesCrossed++;
                last = new Point(a.tileCol(), a.tileRow());
            }
            if (a.tileCol() == predicted.col && a.tileRow() == predicted.row) return tilesCrossed;
        }
        return -1;
    }

    public static void main(String[] args) {
        Maze maze = new Maze();

        testPredictionProjection(maze);
        testPredictionClampedAtWalls(maze);
        testPredictionStoppedPacMan(maze);
        testAmbusherStartsMoving(maze);
        testAmbusherFirstStepLegal(maze);
        testAmbusherTargetsPredictionNotCurrent(maze);
        testAmbusherConvergesOptimally(maze);
        testAmbusherTracksMovingPacMan(maze);
        testAmbusherHoldsOnPrediction(maze);
        testNonAmbushersUnaffected(maze);

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    /** Full projection: 3 tiles along facing with no wall in the way. */
    static void testPredictionProjection(Maze maze) {
        System.out.println("--- testPredictionProjection ---");
        // Row 11 is a fully open corridor.
        check("(5,11) RIGHT -> (8,11)",
                GhostManager.predictPacManTile(maze, new Point(5, 11), Direction.RIGHT).equals(new Point(8, 11)));
        check("(8,11) LEFT -> (5,11)",
                GhostManager.predictPacManTile(maze, new Point(8, 11), Direction.LEFT).equals(new Point(5, 11)));
        // Row 1 is a fully open corridor.
        check("(10,1) LEFT -> (7,1)",
                GhostManager.predictPacManTile(maze, new Point(10, 1), Direction.LEFT).equals(new Point(7, 1)));
        // Vertical corridor at col 7, rows 1..11 all floor.
        check("(7,4) DOWN -> (7,7)",
                GhostManager.predictPacManTile(maze, new Point(7, 4), Direction.DOWN).equals(new Point(7, 7)));
        check("(7,9) UP -> (7,6)",
                GhostManager.predictPacManTile(maze, new Point(7, 9), Direction.UP).equals(new Point(7, 6)));
    }

    /** The prediction must clamp at walls and never land on a wall tile. */
    static void testPredictionClampedAtWalls(Maze maze) {
        System.out.println("--- testPredictionClampedAtWalls ---");
        // (1,11) facing LEFT: border wall at (0,11) — prediction stays put.
        Point p1 = GhostManager.predictPacManTile(maze, new Point(1, 11), Direction.LEFT);
        check("(1,11) LEFT clamps to (1,11)", p1.equals(new Point(1, 11)));
        check("clamped prediction is floor", maze.isFloor(p1.col, p1.row));
        // (8,11) facing DOWN: border wall at (8,12) — prediction stays put.
        Point p2 = GhostManager.predictPacManTile(maze, new Point(8, 11), Direction.DOWN);
        check("(8,11) DOWN clamps to (8,11)", p2.equals(new Point(8, 11)));
        check("clamped prediction is floor", maze.isFloor(p2.col, p2.row));
        // (8,1) facing UP: border wall at (8,0) — prediction stays put.
        Point p3 = GhostManager.predictPacManTile(maze, new Point(8, 1), Direction.UP);
        check("(8,1) UP clamps to (8,1)", p3.equals(new Point(8, 1)));
        // (5,11) facing RIGHT is floor... (5,4) facing RIGHT: (6,4) wall? Row 4 is open,
        // so (5,4)->(8,4) full projection. Use a wall-row gap: (7,2) facing DOWN:
        // (7,3) floor (gap), (7,4) floor (open row), (7,5) floor (gap) -> (7,5).
        Point p4 = GhostManager.predictPacManTile(maze, new Point(7, 2), Direction.DOWN);
        check("(7,2) DOWN -> (7,5)", p4.equals(new Point(7, 5)));
        check("all clamped projections are floor", maze.isFloor(p4.col, p4.row));
    }

    /** A stopped Pac-Man (facing == null) is predicted at his own tile. */
    static void testPredictionStoppedPacMan(Maze maze) {
        System.out.println("--- testPredictionStoppedPacMan ---");
        Point p = GhostManager.predictPacManTile(maze, new Point(5, 11), null);
        check("null facing -> current tile", p.equals(new Point(5, 11)));
    }

    /** A freshly spawned ambusher begins moving on the first tick. */
    static void testAmbusherStartsMoving(Maze maze) {
        System.out.println("--- testAmbusherStartsMoving ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 8, 1, Color.PINK, Ghost.Behavior.AMBUSHER, 2.5);
        Ghost a = mgr.ghosts().get(0);
        mgr.updateAll(DT, maze, 8, 11, Direction.RIGHT);
        check("facing set after first tick", a.facing() != null);
        check("progress advanced", a.progress() > 0);
    }

    /** From (8,1) the tile below is a wall — the first step must be
     *  lateral (LEFT to (7,1) or RIGHT to (9,1)), a legal floor tile. */
    static void testAmbusherFirstStepLegal(Maze maze) {
        System.out.println("--- testAmbusherFirstStepLegal ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 8, 1, Color.PINK, Ghost.Behavior.AMBUSHER, 2.5);
        Ghost a = mgr.ghosts().get(0);
        mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("facing is LEFT or RIGHT (wall below)",
                a.facing() == Direction.LEFT || a.facing() == Direction.RIGHT);
        int nc = a.tileCol() + (a.facing() == Direction.LEFT ? -1
                           : a.facing() == Direction.RIGHT ? 1 : 0);
        check("step tile is floor", maze.isFloor(nc, 1));
    }

    /**
     * The discriminating test: the ambusher must aim at the predicted
     * tile, NOT Pac-Man's current tile.
     *
     * Pac-Man at (4,11) facing RIGHT -> predicted tile (7,11).
     * Ambusher at (5,1): the first BFS step toward (7,11) is RIGHT
     * (via col-7 corridor), while the first step toward (4,11) is LEFT
     * (via col-3 corridor). Only prediction-targeting yields RIGHT.
     */
    static void testAmbusherTargetsPredictionNotCurrent(Maze maze) {
        System.out.println("--- testAmbusherTargetsPredictionNotCurrent ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 5, 1, Color.PINK, Ghost.Behavior.AMBUSHER, 2.5);
        Ghost a = mgr.ghosts().get(0);
        mgr.updateAll(DT, maze, 4, 11, Direction.RIGHT);
        check("first step is RIGHT (toward prediction (7,11), not current (4,11))",
                a.facing() == Direction.RIGHT);
    }

    /**
     * For a spread of spawn/pac pairs, the ambusher must reach the
     * predicted tile in exactly the BFS-optimal number of crossings.
     */
    static void testAmbusherConvergesOptimally(Maze maze) {
        System.out.println("--- testAmbusherConvergesOptimally ---");
        // {ghCol, ghRow, pacCol, pacRow, pacFacing}
        int[][] cases = {
            {5, 1,  4, 11, 2}, // facing index: 0=UP 1=DOWN 2=LEFT 3=RIGHT
            {11, 1, 12, 11, 3},
            {8, 1,  8, 11, 0}, // prediction clamps at bottom border -> (8,11)
            {15, 11, 14, 11, 2},
            {3, 9,  6, 11, 3},
            {7, 1,  7, 11, 1}, // straight down col-7 corridor
        };
        Direction[] dirs = {Direction.UP, Direction.DOWN, Direction.LEFT, Direction.RIGHT};
        for (int[] c : cases) {
            Point pac = new Point(c[2], c[3]);
            Direction facing = dirs[c[4]];
            Point predicted = GhostManager.predictPacManTile(maze, pac, facing);
            int expect = bfsDistance(maze, new Point(c[0], c[1]), predicted);
            int got = runToPrediction(maze, c[0], c[1], c[2], c[3], facing);
            check("ambusher (" + c[0] + "," + c[1] + ") -> pred " + predicted
                    + " crosses optimal " + expect + " tiles (got " + got + ")",
                    got == expect);
        }
    }

    /**
     * Pac-Man walks right along row 11 from (4,11); the ambusher must
     * keep re-planning toward the moving prediction and land on the
     * final predicted tile when Pac-Man stops at (12,11) — whose
     * prediction is clamped at the border... (12,11) RIGHT -> (14,11)?
     * No: (12,11)+3 = (15,11), floor (col 15 is inside the border).
     * So the ambusher must end on (15,11).
     */
    static void testAmbusherTracksMovingPacMan(Maze maze) {
        System.out.println("--- testAmbusherTracksMovingPacMan ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 5, 1, Color.PINK, Ghost.Behavior.AMBUSHER, 2.5);
        Ghost a = mgr.ghosts().get(0);
        int pacCol = 4, pacRow = 11;
        double pacProg = 0.0;
        double pacSpeed = 2.0; // slower than ambusher so it can keep up
        for (int i = 0; i < MAX_TICKS; i++) {
            pacProg += pacSpeed * DT;
            while (pacProg >= 1.0 && pacCol < 12) { pacCol++; pacProg -= 1.0; }
            if (pacCol >= 12) pacProg = 0.0;
            mgr.updateAll(DT, maze, pacCol, pacRow, Direction.RIGHT);
            Point finalPred = GhostManager.predictPacManTile(maze, new Point(12, 11), Direction.RIGHT);
            if (pacCol == 12 && a.tileCol() == finalPred.col && a.tileRow() == finalPred.row) break;
        }
        Point finalPred = GhostManager.predictPacManTile(maze, new Point(12, 11), Direction.RIGHT);
        check("ambusher lands on final predicted tile " + finalPred,
                a.tileCol() == finalPred.col && a.tileRow() == finalPred.row);
    }

    /** Once on the predicted tile, the ambusher holds position (no drift). */
    static void testAmbusherHoldsOnPrediction(Maze maze) {
        System.out.println("--- testAmbusherHoldsOnPrediction ---");
        GhostManager mgr = new GhostManager();
        mgr.spawn(0, 8, 11, Color.PINK, Ghost.Behavior.AMBUSHER, 2.5); // already on (8,11)
        Ghost a = mgr.ghosts().get(0);
        // Pac-Man at (8,11) facing UP: predicted (8,8)? (8,10) wall (row 10 gap at 3,7,11,15).
        // Prediction clamps immediately at (8,10) wall -> stays (8,11). Ambusher is on target.
        for (int i = 0; i < 120; i++) mgr.updateAll(DT, maze, 8, 11, Direction.UP);
        check("stays on predicted tile", a.tileCol() == 8 && a.tileRow() == 11);
        check("facing null (idle on target)", a.facing() == null);
    }

    /** In commit 3h all three Stage 1 ghosts move (Hunter 3f, Ambusher 3g, Patroller 3h). */
    static void testNonAmbushersUnaffected(Maze maze) {
        System.out.println("--- testNonAmbushersUnaffected ---");
        GhostManager mgr = new GhostManager();
        mgr.spawnStage1Ghosts();
        Ghost hun = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.HUNTER));
        Ghost amb = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.AMBUSHER));
        Ghost pat = mgr.ghosts().get(mgr.indexOfBehavior(Ghost.Behavior.PATROLLER));
        for (int i = 0; i < 300; i++) mgr.updateAll(DT, maze, 8, 11, Direction.DOWN);
        check("hunter moved off (5,1)", hun.tileCol() != 5 || hun.tileRow() != 1 || hun.progress() > 0);
        check("ambusher moved off (8,1)", amb.tileCol() != 8 || amb.tileRow() != 1 || amb.progress() > 0);
        check("patroller moved off (11,1) (commit 3h AI active)",
                pat.tileCol() != 11 || pat.tileRow() != 1 || pat.progress() > 0);
    }
}
