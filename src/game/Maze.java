package game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tile-grid maze model (Plan.md commit 2a, spec §12.1).
 * <p>
 * Pure game logic — no Swing dependency. The maze is loaded from a
 * {@code String[]} map where {@code '#'} = wall and any other char = floor.
 * <p>
 * Stage 1 layout: 17 cols × 13 rows, fully enclosed (no tunnel wrap),
 * symmetric, with an open upper corridor for ghost spawning and an open
 * lower corridor for Pac-Man spawning.
 */
public class Maze {

    /** Tile constants. */
    public static final int WALL  = 0;
    public static final int FLOOR = 1;

    /** Pixels per tile (Plan.md convention: 26px, spec §12.1 range 24–28). */
    public static final int TILE = 26;

    // ─── Stage 1 map (17 cols × 13 rows) ───────────────────────────
    // '#' = wall, '.' = floor
    //
    // Design notes:
    //   - Every row is exactly 17 characters wide.
    //   - Rows 1, 4, 6, 9, 11 are fully open corridors (horizontal travel).
    //   - Wall rows (2,3,5,7,8,10) have gaps at cols 3,7,11,15 (0-indexed),
    //     creating four vertical passages through the maze.
    //   - Upper-center (row 1, col 8) is open for ghost spawns.
    //   - Lower-center (row 11, col 8) is open for Pac-Man spawn.
    //   - Fully enclosed: no wrap-around tunnels (spec §18).
    //   - Left-right symmetric (classic Pac-Man inspired).
    //
    // Wall row: ###.###.###.###.#
    //   17 chars, gaps at 0-indexed cols 3, 7, 11, 15
    //
    private static final String[] STAGE1_MAP = {
        "#################",  // row 0:  top border          (17)
        "#...............#", // row 1:  open corridor       (17) — ghost spawn zone
        "###.###.###.###.#", // row 2:  wall blocks         (17) — gaps at 3,7,11,15
        "###.###.###.###.#", // row 3:  wall blocks         (17) — same as row 2
        "#...............#", // row 4:  open corridor       (17)
        "###.###.###.###.#", // row 5:  wall blocks         (17) — same as row 2
        "#...............#", // row 6:  open corridor       (17)
        "###.###.###.###.#", // row 7:  wall blocks         (17) — same as row 2
        "###.###.###.###.#", // row 8:  wall blocks         (17) — same as row 2
        "#...............#", // row 9:  open corridor       (17)
        "###.###.###.###.#", // row 10: wall blocks         (17) — same as row 2
        "#...............#", // row 11: open corridor       (17) — Pac-Man spawn zone
        "#################"  // row 12: bottom border       (17)
    };

    // ─── Instance fields ──────────────────────────────────────────

    private final int[][] tiles;
    private final int cols;
    private final int rows;
    private final List<Point> floorTilesList; // unmodifiable list of all floor tiles

    // ── Pellet overlay (commit 3c, spec §3.2) ─────────────────────
    private final boolean[][] pellet;
    private final int totalPellets;
    private int remainingPellets;

    // ─── Constructors ─────────────────────────────────────────────

    /**
     * Build a maze from an arbitrary string map.
     * {@code '#'} denotes a wall; any other character denotes floor.
     *
     * @param map array of equal-length strings representing rows top-to-bottom
     */
    public Maze(String[] map) {
        if (map == null || map.length == 0) {
            throw new IllegalArgumentException("Maze map must not be empty");
        }
        this.rows = map.length;
        this.cols = map[0].length();
        this.tiles = new int[rows][cols];

        List<Point> floors = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            if (map[r].length() != cols) {
                throw new IllegalArgumentException(
                    "Row " + r + " has length " + map[r].length()
                    + ", expected " + cols);
            }
            for (int c = 0; c < cols; c++) {
                char ch = map[r].charAt(c);
                if (ch == '#') {
                    tiles[r][c] = WALL;
                } else {
                    tiles[r][c] = FLOOR;
                    floors.add(new Point(c, r));
                }
            }
        }
        // Floor tile set never changes after construction.
        this.floorTilesList = Collections.unmodifiableList(floors);

        // Pellet overlay: one pellet per floor tile (commit 3c, spec §3.2).
        this.pellet = new boolean[rows][cols];
        int count = 0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (tiles[r][c] == FLOOR) {
                    pellet[r][c] = true;
                    count++;
                }
            }
        }
        this.totalPellets = count;
        this.remainingPellets = count;
    }

    /** Default constructor: loads the Stage 1 map. */
    public Maze() {
        this(STAGE1_MAP);
    }

    // ─── Accessors ────────────────────────────────────────────────

    /** Number of columns in the grid. */
    public int cols() { return cols; }

    /** Number of rows in the grid. */
    public int rows() { return rows; }

    /** Total number of floor tiles. */
    public int floorCount() { return floorTilesList.size(); }

    /**
     * Unmodifiable list of all floor tile positions.
     * Used for pellet placement (commit 3c) and random tile selection.
     */
    public List<Point> floorTiles() { return floorTilesList; }

    /**
     * Returns the tile type at (col, row).
     *
     * @return {@link #WALL} or {@link #FLOOR}
     */
    public int tile(int c, int r) { return tiles[r][c]; }

    /** Whether the tile at (col, row) is a wall. */
    public boolean isWall(int c, int r) { return tiles[r][c] == WALL; }

    /** Whether the tile at (col, row) is floor. */
    public boolean isFloor(int c, int r) { return tiles[r][c] == FLOOR; }

    /** Whether (col, row) is within grid bounds. */
    public boolean inBounds(int c, int r) {
        return c >= 0 && c < cols && r >= 0 && r < rows;
    }

    /**
     * Whether moving from tile (c, r) in the given direction stays
     * within bounds and does not hit a wall.
     */
    public boolean canMove(int c, int r, Direction dir) {
        int nc = c, nr = r;
        switch (dir) {
            case UP:    nr--; break;
            case DOWN:  nr++; break;
            case LEFT:  nc--; break;
            case RIGHT: nc++; break;
            default:    return false;
        }
        return inBounds(nc, nr) && !isWall(nc, nr);
    }

    /**
     * Pick a random floor tile using the provided RNG.
     * Used for safe-square placement (commit 5b) and ghost spawning.
     *
     * @return a random floor {@link Point}
     */
    public Point randomFloorTile(Random rng) {
        return floorTilesList.get(rng.nextInt(floorTilesList.size()));
    }

    // ─── Pathfinding (commit 3e, spec §3.3) ───────────────────────

    /**
     * First tile of a shortest path from {@code from} to {@code to}
     * over floor tiles (BFS, 4-neighbors).
     * <p>
     * Ghost AI (commits 3f–3h) calls this each time a ghost is at a
     * tile center: the returned tile is the one to step onto next.
     * Because BFS on an unweighted grid is optimal, repeatedly calling
     * {@code pathNextStep(cur, target)} converges on the target in
     * exactly the shortest distance steps.
     *
     * @param from current tile (must be a floor tile)
     * @param to   target tile (must be a floor tile)
     * @return the floor tile adjacent to {@code from} to step onto first,
     *         or {@code null} if either point is a wall or out of
     *         bounds, if {@code from} equals {@code to} (no step
     *         needed), or if {@code to} is unreachable from {@code from}
     */
    public Point pathNextStep(Point from, Point to) {
        if (from == null || to == null) return null;
        if (!isFloor(from.col, from.row) || !isFloor(to.col, to.row)) return null;
        if (from.equals(to)) return null;

        boolean[][] visited = new boolean[rows][cols];
        Point[][] prev = new Point[rows][cols];
        ArrayDeque<Point> queue = new ArrayDeque<>();

        visited[from.row][from.col] = true;
        queue.add(from);

        // BFS from `from`; stop as soon as `to` is reached.
        while (!queue.isEmpty() && !visited[to.row][to.col]) {
            Point cur = queue.poll();
            for (Direction d : Direction.values()) {
                int nc = cur.col, nr = cur.row;
                switch (d) {
                    case UP:    nr--; break;
                    case DOWN:  nr++; break;
                    case LEFT:  nc--; break;
                    case RIGHT: nc++; break;
                }
                if (inBounds(nc, nr) && isFloor(nc, nr) && !visited[nr][nc]) {
                    visited[nr][nc] = true;
                    prev[nr][nc] = cur;
                    queue.add(new Point(nc, nr));
                }
            }
        }

        if (!visited[to.row][to.col]) return null; // unreachable

        // Walk back from `to` along BFS parents until the parent is
        // `from`; the tile at that point is the first step of the path.
        Point step = to;
        while (prev[step.row][step.col] != null
                && !prev[step.row][step.col].equals(from)) {
            step = prev[step.row][step.col];
        }
        if (prev[step.row][step.col] == null) return null; // defensive
        return step;
    }

    // ─── Pellet accessors (commit 3c) ─────────────────────────────

    /** Whether a pellet currently exists at (col, row). */
    public boolean hasPellet(int c, int r) {
        return inBounds(c, r) && pellet[r][c];
    }

    /** Total number of pellets placed at maze construction. */
    public int totalPelletCount() { return totalPellets; }

    /** Number of pellets not yet collected. */
    public int pelletCount() { return remainingPellets; }

    /** Remove the pellet at (col, row), if present. */
    public void removePellet(int c, int r) {
        if (inBounds(c, r) && pellet[r][c]) {
            pellet[r][c] = false;
            remainingPellets--;
        }
    }

    // ─── Pixel dimensions ─────────────────────────────────────────

    /** Total pixel width of the rendered maze. */
    public int pixelWidth() { return cols * TILE; }

    /** Total pixel height of the rendered maze. */
    public int pixelHeight() { return rows * TILE; }

    // ─── Reset ────────────────────────────────────────────────────

    /**
     * Reset the maze to its initial state.
     * Restores the pellet overlay (commit 3c, spec §18 restart behavior).
     */
    public void reset() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                pellet[r][c] = (tiles[r][c] == FLOOR);
            }
        }
        remainingPellets = totalPellets;
    }

    // ─── Verification main (Plan.md commit 2a) ────────────────────

    /**
     * Tiny verification entry point: prints grid dimensions and
     * floor tile count, plus a visual ASCII dump of the maze.
     * Run: {@code java -cp src game.Maze}
     */
    public static void main(String[] args) {
        Maze maze = new Maze();
        System.out.println("=== Maze Verification (Commit 2a) ===");
        System.out.println("Grid dimensions : " + maze.cols() + " cols x " + maze.rows() + " rows");
        System.out.println("Floor tile count: " + maze.floorCount());
        System.out.println("Pixel size      : " + maze.pixelWidth() + " x " + maze.pixelHeight());
        System.out.println();
        System.out.println("Maze layout:");
        for (int r = 0; r < maze.rows(); r++) {
            StringBuilder sb = new StringBuilder();
            for (int c = 0; c < maze.cols(); c++) {
                sb.append(maze.isWall(c, r) ? '#' : '.');
            }
            System.out.printf("  row %2d: %s%n", r, sb);
        }

        // Sanity checks
        assert maze.cols() == 17 : "Expected 17 cols, got " + maze.cols();
        assert maze.rows() == 13 : "Expected 13 rows, got " + maze.rows();

        // Verify fully enclosed (all border tiles are walls)
        boolean enclosed = true;
        for (int c = 0; c < maze.cols(); c++) {
            if (!maze.isWall(c, 0) || !maze.isWall(c, maze.rows() - 1)) enclosed = false;
        }
        for (int r = 0; r < maze.rows(); r++) {
            if (!maze.isWall(0, r) || !maze.isWall(maze.cols() - 1, r)) enclosed = false;
        }
        System.out.println();
        System.out.println("Fully enclosed: " + enclosed);

        // Verify spawn areas are open
        boolean pacSpawnOpen = maze.isFloor(8, 11);   // lower-center
        boolean ghostSpawnOpen = maze.isFloor(8, 1);  // upper-center
        System.out.println("Pac-Man spawn (8,11) open:   " + pacSpawnOpen);
        System.out.println("Ghost spawn   (8,1) open:   " + ghostSpawnOpen);

        if (enclosed && pacSpawnOpen && ghostSpawnOpen) {
            System.out.println("\n✓ All checks passed.");
        } else {
            System.out.println("\n✗ Some checks failed!");
            System.exit(1);
        }
    }
}
