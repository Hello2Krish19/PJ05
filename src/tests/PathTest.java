import game.Maze;
import game.Point;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Headless verification of commit 3e: Maze.pathNextStep (BFS, 4-neighbors).
 *
 * Run:
 *   cd src && javac Main.java ui/*.java game/*.java game/pacman/*.java game/ghosts/*.java tests/PathTest.java
 *   cd tests && java -cp ..:. PathTest
 */
public class PathTest {

    static int passed = 0, failed = 0;

    static void check(String label, boolean cond) {
        if (cond) { passed++; System.out.println("  PASS: " + label); }
        else      { failed++; System.out.println("  FAIL: " + label); }
    }

    /** Independent reference BFS distance between two floor tiles (-1 if unreachable). */
    static int bfsDistance(Maze maze, Point a, Point b) {
        if (!maze.isFloor(a.col, a.row) || !maze.isFloor(b.col, b.row)) return -1;
        int[][] dist = new int[maze.rows()][maze.cols()];
        for (int[] row : dist) Arrays.fill(row, -1);
        ArrayDeque<Point> q = new ArrayDeque<>();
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

    /** Simulate ghost stepping via pathNextStep until target; return step count (-1 if stuck). */
    static int stepsCounted(Maze maze, Point from, Point to) {
        Point cur = from;
        int steps = 0;
        while (!cur.equals(to)) {
            Point next = maze.pathNextStep(cur, to);
            if (next == null) return -1;
            cur = next;
            if (++steps > 1000) return -1;
        }
        return steps;
    }

    public static void main(String[] args) {
        Maze maze = new Maze();

        testDegenerateCases(maze);
        testAdjacentAndStraight(maze);
        testWallDetour(maze);
        testConvergenceOptimality(maze);
        testUnreachableSealedTile();
        testStepAlwaysAdjacentFloor(maze);

        System.out.println("\n=== Results: " + passed + " passed, " + failed + " failed ===");
        if (failed > 0) System.exit(1);
    }

    /** Same point, null args, wall args all return null. */
    static void testDegenerateCases(Maze maze) {
        System.out.println("--- testDegenerateCases ---");
        Point p = new Point(8, 11);
        check("from == to returns null", maze.pathNextStep(p, p) == null);
        check("null from returns null", maze.pathNextStep(null, p) == null);
        check("null to returns null", maze.pathNextStep(p, null) == null);
        check("wall from returns null", maze.pathNextStep(new Point(0, 0), p) == null);   // border wall
        check("wall to returns null", maze.pathNextStep(p, new Point(2, 2)) == null);     // interior wall
    }

    /** Adjacent tile → that tile. Straight corridor → correct first step. */
    static void testAdjacentAndStraight(Maze maze) {
        System.out.println("--- testAdjacentAndStraight ---");
        check("adjacent right",
            maze.pathNextStep(new Point(8, 11), new Point(9, 11)).equals(new Point(9, 11)));
        // col 7 is a vertical corridor (rows 1-11 open)
        check("straight up col 7",
            maze.pathNextStep(new Point(7, 11), new Point(7, 1)).equals(new Point(7, 10)));
        check("straight down col 7",
            maze.pathNextStep(new Point(7, 1), new Point(7, 11)).equals(new Point(7, 2)));
        check("straight right row 11",
            maze.pathNextStep(new Point(1, 11), new Point(15, 11)).equals(new Point(2, 11)));
        check("straight left row 1",
            maze.pathNextStep(new Point(15, 1), new Point(1, 1)).equals(new Point(14, 1)));
    }

    /** (8,11)→(5,1): (8,10) is a wall, so must detour via col 7 (13 steps)
     *  rather than col 3 (17 steps). First step must be LEFT. */
    static void testWallDetour(Maze maze) {
        System.out.println("--- testWallDetour ---");
        Point from = new Point(8, 11), to = new Point(5, 1);
        Point first = maze.pathNextStep(from, to);
        check("detour first step is left to (7,11)", first != null && first.equals(new Point(7, 11)));
        int steps = stepsCounted(maze, from, to);
        int expect = bfsDistance(maze, from, to);
        check("detour converges in optimal " + expect + " steps (got " + steps + ")", steps == expect);
    }

    /** Repeated pathNextStep must reach the target in exactly the BFS-optimal number of steps. */
    static void testConvergenceOptimality(Maze maze) {
        System.out.println("--- testConvergenceOptimality ---");
        Point target = new Point(15, 1);
        Point[] starts = {
            new Point(1, 11), new Point(8, 11), new Point(11, 6),
            new Point(3, 9),  new Point(15, 11), new Point(7, 4)
        };
        for (Point s : starts) {
            int steps = stepsCounted(maze, s, target);
            int expect = bfsDistance(maze, s, target);
            check(s + " -> " + target + " in optimal " + expect + " steps (got " + steps + ")",
                steps == expect);
        }
    }

    /** A floor tile fully walled off is unreachable: null in both directions. */
    static void testUnreachableSealedTile() {
        System.out.println("--- testUnreachableSealedTile ---");
        Maze sealed = new Maze(new String[] {
            "#####",
            "#.###",
            "###.#",
            "#...#",
            "#####"
        });
        Point sealedTile = new Point(1, 1); // surrounded by walls
        Point openTile = new Point(3, 3);
        check("sealed tile is actually floor", sealed.isFloor(sealedTile.col, sealedTile.row));
        check("open -> sealed returns null", sealed.pathNextStep(openTile, sealedTile) == null);
        check("sealed -> open returns null", sealed.pathNextStep(sealedTile, openTile) == null);
        // but open-region pathing still works in the sealed maze
        check("open region path works",
            sealed.pathNextStep(new Point(1, 3), new Point(3, 3)).equals(new Point(2, 3)));
    }

    /** For a spread of from/to pairs, the returned step must be an adjacent floor tile. */
    static void testStepAlwaysAdjacentFloor(Maze maze) {
        System.out.println("--- testStepAlwaysAdjacentFloor ---");
        Point target = new Point(3, 4);
        int bad = 0, checked = 0;
        for (Point s : maze.floorTiles()) {
            if (s.equals(target)) continue;
            if (bfsDistance(maze, s, target) < 0) continue; // only reachable pairs
            Point step = maze.pathNextStep(s, target);
            checked++;
            if (step == null) { bad++; continue; }
            if (!maze.isFloor(step.col, step.row)) { bad++; continue; }
            if (Math.abs(step.col - s.col) + Math.abs(step.row - s.row) != 1) { bad++; continue; }
        }
        check("all " + checked + " reachable first-steps are adjacent floor tiles", bad == 0);
    }
}
