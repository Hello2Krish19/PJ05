package game.ghosts;

import game.Direction;
import game.Maze;
import game.Point;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Manages the list of ghosts (Plan.md commit 3d, spec §3.2).
 * <p>
 * Pure game logic — no Swing dependency.
 * <p>
 * Ghosts pass freely through one another (spec §3.2 / §18):
 * no ghost–ghost collision is ever tested.
 * <p>
 * Commit 3d: spawn + rendering access. Commit 3f: Hunter AI.
 * Commit 3g: Ambusher AI. Commit 3h: Patroller AI.
 */
public class GhostManager {

    /** RNG for Patroller random-wander choices (commit 3h). */
    private final Random rng = new Random();

    /**
     * Number of tiles the Ambusher projects ahead of Pac-Man along his
     * facing direction (spec §3.3, Plan commit 3g). Tunable constant.
     */
    public static final int AMBUSHER_LOOKAHEAD = 3;

    /**
     * Minimum speed fraction at zero distance (commit 3j, spec §13.3).
     * At distance d (tile units) a ghost moves at
     * {@code base × (SLOW_FLOOR + (1 - SLOW_FLOOR) × d / (1 + d))}:
     * 30% of base when touching Pac-Man, ≈full base once a few tiles away.
     */
    public static final double SLOW_FLOOR = 0.3;

    private final List<Ghost> ghosts = new ArrayList<>();

    // ── Spawning ────────────────────────────────────────────────────

    /**
     * Spawn the Stage 1 trio: 1 Hunter (red), 1 Ambusher (pink), 1 Patroller (cyan).
     * Placed in the upper-center row 1, well separated (spec §12.1).
     * Speed: 2.5 tiles/s (spec §13.1).
     * <p>
     * Spawn positions: (5,1), (8,1), (11,1) — symmetric, 3 tiles apart.
     */
    public void spawnStage1Ghosts() {
        ghosts.clear();
        double speed = 2.5;
        spawn(0, 5, 1,  new Color(0xff0000), Ghost.Behavior.HUNTER,    speed);
        spawn(1, 8, 1,  new Color(0xffb8ff), Ghost.Behavior.AMBUSHER,  speed);
        spawn(2, 11, 1, new Color(0x00ffff), Ghost.Behavior.PATROLLER, speed);
    }

    /**
     * Spawn a ghost at an arbitrary tile (commit 3f, for AI testing and
     * future Stage 2 group placement).
     *
     * @throws IllegalArgumentException if the tile is not floor
     */
    public void spawn(int id, int col, int row, Color color,
                      Ghost.Behavior behavior, double speedTiles) {
        if (mazeRef != null && !mazeRef.isFloor(col, row)) {
            throw new IllegalArgumentException("Cannot spawn ghost on wall tile " + col + "," + row);
        }
        ghosts.add(new Ghost(id, col, row, color, behavior, speedTiles));
    }

    /** Maze reference used to validate spawn tiles; set by {@link #updateAll}. */
    private Maze mazeRef;

    /**
     * Index of the first ghost with the given behavior, or -1 if none.
     */
    public int indexOfBehavior(Ghost.Behavior b) {
        for (int i = 0; i < ghosts.size(); i++) {
            if (ghosts.get(i).behavior() == b) return i;
        }
        return -1;
    }

    /** Remove all ghosts. */
    public void clear() {
        ghosts.clear();
    }

    // ── Accessors ───────────────────────────────────────────────────

    /** Unmodifiable view of all ghosts. */
    public List<Ghost> ghosts() {
        return Collections.unmodifiableList(ghosts);
    }

    /** Whether any ghost is still alive. */
    public boolean isAnyAlive() {
        for (Ghost g : ghosts) {
            if (g.alive()) return true;
        }
        return false;
    }

    /** Number of alive ghosts. */
    public int aliveCount() {
        int n = 0;
        for (Ghost g : ghosts) {
            if (g.alive()) n++;
        }
        return n;
    }

    // ── Update ──────────────────────────────────────────────────────

    /**
     * Update all ghosts by dt seconds.
     * <p>
     * Commit 3f: HUNTER AI. Commit 3g: AMBUSHER AI. Commit 3h: PATROLLER AI.
     * Commit 3j: proximity slowdown — each ghost's effective speed is scaled
     * down as it approaches Pac-Man (spec §13.3), derived from the base speed
     * so Stage 2 kill-scaling (spec §13.2) keeps working on the base.
     *
     * @param dt     elapsed seconds
     * @param maze   maze model (for wall checks + pathfinding)
     * @param pacCol Pac-Man's current tile column (for AI targeting)
     * @param pacRow Pac-Man's current tile row
     * @param pacFacing Pac-Man's current facing (for Ambusher prediction, commit 3g)
     * @param pacPx    Pac-Man's pixel x (commit 3j proximity distance)
     * @param pacPy    Pac-Man's pixel y
     */
    public void updateAll(double dt, Maze maze, int pacCol, int pacRow,
                           game.Direction pacFacing, double pacPx, double pacPy) {
        this.mazeRef = maze;
        Point pac = new Point(pacCol, pacRow);
        for (Ghost g : ghosts) {
            if (!g.alive() || !g.moving()) continue;
            g.setEffectiveSpeed(proximitySpeed(g.baseSpeedTiles(), pacPx, pacPy, g));
            dispatch(g, dt, maze, pac, pacFacing);
        }
    }

    /**
     * Commit 3j (spec §13.3): effective speed for a ghost at the given pixel
     * distance from Pac-Man. Full base speed at distance, reduced toward
     * {@code base × SLOW_FLOOR} as the ghost approaches:
     * <pre>
     *   factor = SLOW_FLOOR + (1 - SLOW_FLOOR) × d / (1 + d)      (d in tiles)
     * </pre>
     * {@code d} comes from the ghost's and Pac-Man's pixel centers (origin
     * cancels in the difference, so callers may pass origin-0 pixels).
     */
    public static double proximitySpeed(double base, double pacPx, double pacPy, Ghost g) {
        double dx = g.pixelX(0) - pacPx;
        double dy = g.pixelY(0) - pacPy;
        double d = Math.sqrt(dx * dx + dy * dy) / Maze.TILE;
        double factor = SLOW_FLOOR + (1.0 - SLOW_FLOOR) * d / (1.0 + d);
        return base * factor;
    }

    /**
     * Backward-compatible updateAll for AI tests (pre-commit 3j): no pixel
     * positions are supplied, so proximity slowdown is skipped and every
     * ghost moves at its base speed. Production ticks use the
     * 7-argument overload from {@code GameLogic}.
     */
    public void updateAll(double dt, Maze maze, int pacCol, int pacRow,
                           game.Direction pacFacing) {
        this.mazeRef = maze;
        Point pac = new Point(pacCol, pacRow);
        for (Ghost g : ghosts) {
            if (!g.alive() || !g.moving()) continue;
            g.setEffectiveSpeed(g.baseSpeedTiles());
            dispatch(g, dt, maze, pac, pacFacing);
        }
    }

    /** Behavior dispatch shared by both updateAll overloads. */
    private void dispatch(Ghost g, double dt, Maze maze, Point pac, game.Direction pacFacing) {
        switch (g.behavior()) {
            case HUNTER:
                tickHunter(g, dt, maze, pac);
                break;
            case AMBUSHER:
                tickAmbusher(g, dt, maze, pac, pacFacing);
                break;
            case PATROLLER:
                tickPatroller(g, dt, maze);
                break;
        }
    }

    /**
     * Ambusher AI (commit 3g, spec §3.3): predict where Pac-Man
     * <em>will be</em> and take the quickest route to that predicted
     * tile rather than his present tile.
     * <p>
     * Prediction: Pac-Man's current tile projected {@link #AMBUSHER_LOOKAHEAD}
     * tiles along his {@code facing} direction, clamped at walls. If Pac-Man
     * is stopped ({@code facing == null}) the predicted tile is simply his
     * current tile (no information to project from).
     * <p>
     * At every tile center the ghost re-plans via {@link Maze#pathNextStep}
     * toward the predicted tile and sets its heading to the first step —
     * the same optimal-convergence mechanism the Hunter uses (commit 3f),
     * only aimed at a different target. Sub-tile motion mirrors the
     * Hunter's advance loop.
     */
    private void tickAmbusher(Ghost g, double dt, Maze maze, Point pac, Direction pacFacing) {
        Direction facing = g.facing();

        // ── At (or near) a tile center: (re)plan toward predicted tile ──
        if (g.isAtTileCenter()) {
            Point predicted = predictPacManTile(maze, pac, pacFacing);
            facing = directionTo(g, predicted); // null == on target / no route
            if (facing == null) {
                g.setFacing(null);
                return; // hold position
            }
            g.setFacing(facing);
        }
        if (facing == null) return;

        // ── Advance along facing, snapping across tile centers ─────────
        double p = g.progress() + g.speedTiles() * dt;
        while (p >= 1.0) {
            int nc = g.tileCol(), nr = g.tileRow();
            switch (facing) {
                case UP:    nr--; break;
                case DOWN:  nr++; break;
                case LEFT:  nc--; break;
                case RIGHT: nc++; break;
            }
            g.setTile(nc, nr);
            p -= 1.0;
            if (!maze.canMove(nc, nr, facing)) {
                g.setProgress(0.0);
                g.setFacing(null);
                return;
            }
        }
        g.setProgress(p);
    }

    /**
     * Pac-Man's predicted tile: his current tile projected
     * {@link #AMBUSHER_LOOKAHEAD} tiles along {@code pacFacing}, clamped
     * at walls (spec §3.3). A null facing (stopped Pac-Man) yields his
     * current tile. The clamp stops at the first wall in the line, so
     * the prediction never lands on or beyond a wall.
     */
    public static Point predictPacManTile(Maze maze, Point pac, Direction pacFacing) {
        if (pacFacing == null) return pac;
        int c = pac.col, r = pac.row;
        for (int i = 0; i < AMBUSHER_LOOKAHEAD; i++) {
            int nc = c, nr = r;
            switch (pacFacing) {
                case UP:    nr--; break;
                case DOWN:  nr++; break;
                case LEFT:  nc--; break;
                case RIGHT: nc++; break;
            }
            if (!maze.isFloor(nc, nr)) break; // clamped at wall
            c = nc;
            r = nr;
        }
        return new Point(c, r);
    }

    /**
     * Hunter AI (commit 3f, spec §3.3): pursue Pac-Man's current tile.
     * <p>
     * At every tile center the ghost re-plans via {@link Maze#pathNextStep}
     * and sets its heading to the first step of a shortest path toward
     * Pac-Man. Because {@code pathNextStep} is optimal on an unweighted
     * grid, this converges in exactly the shortest-path number of tiles
     * and can never be trapped facing a dead end (verified in
     * tests/HunterTest.java). Re-planning at each center — rather than
     * greedily continuing straight — is what keeps the path optimal even
     * when a Manhattan-greedy heading would wander into a dead-end pocket.
     * <p>
     * Sub-tile motion mirrors {@code GameLogic.tickPacMan}: advance
     * {@code speed*dt} tiles, snapping across tile centers, stop at walls.
     */
    private void tickHunter(Ghost g, double dt, Maze maze, Point pac) {
        Direction facing = g.facing();

        // ── At (or near) a tile center: (re)plan toward Pac-Man ────────
        if (g.isAtTileCenter()) {
            facing = directionTo(g, pac); // null == on target / no route
            if (facing == null) {
                g.setFacing(null);
                return; // hold position
            }
            g.setFacing(facing);
        }
        if (facing == null) return;

        // ── Advance along facing, snapping across tile centers ─────────
        double p = g.progress() + g.speedTiles() * dt;
        while (p >= 1.0) {
            int nc = g.tileCol(), nr = g.tileRow();
            switch (facing) {
                case UP:    nr--; break;
                case DOWN:  nr++; break;
                case LEFT:  nc--; break;
                case RIGHT: nc++; break;
            }
            g.setTile(nc, nr);
            p -= 1.0;
            if (!maze.canMove(nc, nr, facing)) {
                g.setProgress(0.0);
                g.setFacing(null);
                return;
            }
        }
        g.setProgress(p);
    }

    /**
     * Heading of the first step toward {@code pac} from the ghost's tile,
     * or {@code null} when already on the target tile (or no route — cannot
     * happen in the fully-connected Stage 1 maze).
     */
    private Direction directionTo(Ghost g, Point pac) {
        Point step = mazeRef.pathNextStep(new Point(g.tileCol(), g.tileRow()), pac);
        if (step == null) return null;
        return delta(g.tileCol(), g.tileRow(), step.col, step.row);
    }

    /** Unit direction from tile (c1,r1) to its 4-neighbor (c2,r2). */
    private static Direction delta(int c1, int r1, int c2, int r2) {
        if (c2 == c1 + 1) return Direction.RIGHT;
        if (c2 == c1 - 1) return Direction.LEFT;
        if (r2 == r1 + 1) return Direction.DOWN;
        if (r2 == r1 - 1) return Direction.UP;
        return null;
    }

    // ── Patroller AI (commit 3h) ────────────────────────────────────
/**
 * Patroller AI (commit 3h, spec §3.3): wanders the maze randomly,
 * never targeting Pac-Man.
 * <p>
 * At every tile center, the ghost randomly selects a valid direction.
 * If the ghost arrived moving and multiple directions are available,
 * the reversal of its arrival direction is excluded.
 * In a dead end, reversal is allowed because there is no alternative.
 * <p>
 * Like the Hunter and Ambusher, the Patroller re-picks its direction
 * at the top of each tick while {@code isAtTileCenter()} is true.
 * This can result in multiple random choices near a tile center,
 * which is acceptable for random wandering.
 * <p>
 * Sub-tile motion mirrors the Hunter's advance loop.
 */
    private void tickPatroller(Ghost g, double dt, Maze maze) {
    Direction facing = g.facing();

    // Re-pick direction at each tile center.
    if (g.isAtTileCenter()) {
        facing = pickPatrolDirection(g, maze, facing);

        if (facing == null) {
            g.setFacing(null);
            return;
        }

        g.setFacing(facing);
    }

    if (facing == null) return;

    // Advance along facing, snapping across tile centers.
    double p = g.progress() + g.speedTiles() * dt;
    while (p >= 1.0) {
        int nc = g.tileCol(), nr = g.tileRow();

        switch (facing) {
            case UP:    nr--; break;
            case DOWN:  nr++; break;
            case LEFT:  nc--; break;
            case RIGHT: nc++; break;
        }

        g.setTile(nc, nr);
        p -= 1.0;

        if (!maze.canMove(nc, nr, facing)) {
            g.setProgress(0.0);
            g.setFacing(null);
            return;
        }
    }

    g.setProgress(p);
}

    /**
     * Choose a random patrol direction for the ghost at its current tile.
     * <p>
     * Gathers all floor-neighbor directions. If the ghost arrived moving
     * ({@code arrival != null}) and there are 2+ options, the reversal of
     * {@code arrival} is excluded (spec §3.3 wander rule). Returns a random
     * direction from the remaining options, or {@code null} if the tile has
     * no floor neighbor (cannot occur in the fully-connected Stage 1 maze).
     *
     * @param arrival the direction the ghost was traveling to reach this
     *                tile (used to exclude a reversal), or {@code null} when
     *                the ghost is choosing its first heading (spawn/stop).
     */
    private Direction pickPatrolDirection(Ghost g, Maze maze, Direction arrival) {
        List<Direction> options = new ArrayList<>();
        for (Direction d : Direction.values()) {
            if (maze.canMove(g.tileCol(), g.tileRow(), d)) {
                options.add(d);
            }
        }
        if (options.isEmpty()) return null;

        // Exclude reversal when alternatives exist (spec §3.3 wander rule).
        if (arrival != null && options.size() > 1) {
            options.remove(reversalOf(arrival));
        }
        if (options.isEmpty()) return null;

        return options.get(rng.nextInt(options.size()));
    }

    /** The opposite of the given direction. */
    private static Direction reversalOf(Direction d) {
        switch (d) {
            case UP:    return Direction.DOWN;
            case DOWN:  return Direction.UP;
            case LEFT:  return Direction.RIGHT;
            case RIGHT: return Direction.LEFT;
            default:    return null;
        }
    }
}
