package game.ghosts;

import game.Direction;
import game.Maze;

import java.awt.Color;

/**
 * Ghost entity (Plan.md commit 3d, spec §3.2 / §3.3).
 * <p>
 * Pure game logic — no Swing dependency. Position is tracked in tile-grid
 * coordinates with fractional progress for smooth sub-tile movement,
 * mirroring the {@link game.pacman.PacMan} model.
 * <p>
 * Three behavior types exist (spec §3.3):
 * <ul>
 *   <li>{@link Behavior#HUNTER} — BFS to Pac-Man's current tile (commit 3f)</li>
 *   <li>{@link Behavior#AMBUSHER} — BFS to predicted tile ahead of Pac-Man (commit 3g)</li>
 *   <li>{@link Behavior#PATROLLER} — random wander at intersections (commit 3h)</li>
 * </ul>
 * In commit 3d ghosts are spawned but do not yet move (behavior AIs arrive in 3f–3h).
 */
public class Ghost {

    /** Ghost AI behavior type (spec §3.3). */
    public enum Behavior { HUNTER, AMBUSHER, PATROLLER }

    // ── Identity ────────────────────────────────────────────────────

    /** Unique ID for rendering phase offsets (commit 3d bobbing). */
    private final int id;

    // ── Position (tile-grid, same model as PacMan) ──────────────────

    private int tileCol;
    private int tileRow;

    /** Fractional progress along {@link #facing}, 0.0–1.0. */
    private double progress;

    // ── Movement ────────────────────────────────────────────────────

    /** Current direction of travel. {@code null} = stopped/idle. */
    private Direction facing;

    /** Speed in tiles per second (effective; modulated by proximity, spec §13.3). */
    private double speedTiles;

    /** Base speed before proximity modulation (commit 3j, spec §13.3). */
    private double baseSpeedTiles;

    // ── Appearance ──────────────────────────────────────────────────

    /** Render color — red, pink, cyan in Stage 1 (spec §3.2). */
    private Color color;

    /** Half-size flag for Stage 2 small ghosts (spec §4.3). */
    private boolean small;

    // ── State ───────────────────────────────────────────────────────

    /** Whether this ghost is still alive (killed in Stage 2, spec §4.4). */
    private boolean alive;

    /** Whether this ghost is currently moving (Stage 2 idle phase, spec §4.4). */
    private boolean moving;

    /**
     * Whether this ghost flees Pac-Man instead of hunting (Stage 2,
     * spec §4.4.2). When true, {@code GhostManager.dispatch} routes this
     * ghost through the flee AI regardless of its {@link #behavior}.
     */
    private boolean fleeing;

    // ── Behavior ────────────────────────────────────────────────────

    /** AI behavior type (spec §3.3). */
    private Behavior behavior;

    // ── Construction ────────────────────────────────────────────────

    /**
     * Create a ghost at the given tile.
     *
     * @param id         unique identifier (used for render phase offset)
     * @param col        spawn column
     * @param row        spawn row
     * @param color      render color
     * @param behavior   AI behavior type
     * @param speedTiles base speed in tiles/second
     */
    public Ghost(int id, int col, int row, Color color, Behavior behavior, double speedTiles) {
        this.id = id;
        this.tileCol = col;
        this.tileRow = row;
        this.progress = 0.0;
        this.facing = null;
        this.baseSpeedTiles = speedTiles;
        this.speedTiles = speedTiles;
        this.color = color;
        this.small = false;
        this.alive = true;
        this.moving = true;
        this.behavior = behavior;
        this.fleeing = false;
    }

    // ── Getters ─────────────────────────────────────────────────────

    public int id() { return id; }
    public int tileCol() { return tileCol; }
    public int tileRow() { return tileRow; }
    public double progress() { return progress; }
    public Direction facing() { return facing; }
    public double speedTiles() { return speedTiles; }
    public double baseSpeedTiles() { return baseSpeedTiles; }
    public Color color() { return color; }
    public boolean small() { return small; }
    public boolean alive() { return alive; }
    public boolean moving() { return moving; }
    public boolean fleeing() { return fleeing; }
    public Behavior behavior() { return behavior; }

    /**
     * True when the ghost is at or near a tile center (within the cornering window).
     * Same tolerance as {@link game.pacman.PacMan#isAtTileCenter()}.
     */
    public boolean isAtTileCenter() { return progress < 0.1; }

    // ── Setters (called by GhostManager / GameLogic during tick) ────

    public void setTile(int col, int row) {
        this.tileCol = col;
        this.tileRow = row;
    }

    public void setProgress(double p) { this.progress = p; }
    public void setFacing(Direction d) { this.facing = d; }
    /**
     * Set the base speed (tiles/sec). Stage 2 kill-scaling (spec §13.2)
     * updates the base this way; proximity modulation (commit 3j, spec §13.3)
     * derives the effective speed from it each tick.
     */
    public void setSpeedTiles(double s) {
        this.baseSpeedTiles = s;
        this.speedTiles = s;
    }

    /** Set only the effective speed (commit 3j proximity modulation). */
    public void setEffectiveSpeed(double s) { this.speedTiles = s; }
    public void setColor(Color c) { this.color = c; }
    public void setSmall(boolean s) { this.small = s; }
    public void setAlive(boolean a) { this.alive = a; }
    public void setMoving(boolean m) { this.moving = m; }
    /** Set flee mode (Stage 2, spec §4.4.2). */
    public void setFleeing(boolean f) { this.fleeing = f; }

    // ── Pixel position (for rendering) ──────────────────────────────

    /**
     * Pixel x-coordinate of the ghost's center, given the maze origin.
     */
    public double pixelX(int originX) {
        double base = originX + tileCol * Maze.TILE + Maze.TILE / 2.0;
        if (facing == null) return base;
        switch (facing) {
            case RIGHT: return base + progress * Maze.TILE;
            case LEFT:  return base - progress * Maze.TILE;
            default:    return base;
        }
    }

    /**
     * Pixel y-coordinate of the ghost's center, given the maze origin.
     */
    public double pixelY(int originY) {
        double base = originY + tileRow * Maze.TILE + Maze.TILE / 2.0;
        if (facing == null) return base;
        switch (facing) {
            case DOWN: return base + progress * Maze.TILE;
            case UP:   return base - progress * Maze.TILE;
            default:   return base;
        }
    }
}
