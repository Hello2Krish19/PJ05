package game.pacman;

import game.Direction;
import game.Maze;

import java.awt.Color;

/**
 * Pac-Man entity (Plan.md commit 3a, spec §3.2 / §13.1).
 * <p>
 * Pure game logic — no Swing dependency. Position is tracked in tile-grid
 * coordinates with a fractional progress value for smooth sub-tile movement.
 * <p>
 * The movement tick itself is driven by {@code GameLogic.tickPacMan} which
 * calls the setters below; this class holds state and exposes accessors.
 */
public class PacMan {

    /** Base speed in tiles per second (spec §13.1, Stage 1). */
    public static final double BASE_SPEED = 3.0;

    /** Cheat (F key): speed multiplier applied to the base while active. */
    public static final double SUPER_SPEED_FACTOR = 2.0;

    /** Default spawn: lower-center (spec §12.1). */
    public static final int SPAWN_COL = 8;
    public static final int SPAWN_ROW = 11;

    // ── Position ──────────────────────────────────────────────────────

    private int tileCol;
    private int tileRow;

    /**
     * Fractional progress along {@link #facing}, in tile units.
     * 0.0 = at the center of (tileCol, tileRow).
     * 1.0 = at the center of the next tile in the facing direction.
     * When the tick advances past 1.0, the tile is snapped and progress wraps.
     */
    private double progress;

    // ── Movement ──────────────────────────────────────────────────────

    /** Current direction of travel. {@code null} = stopped/idle. */
    private Direction facing;

    /** Last direction pressed by the player (buffered for cornering, spec §8). */
    private Direction desired;

    /** Speed in tiles per second (effective; modulated by proximity, spec §13.3). */
    private double speedTiles;

    /** Base speed before proximity modulation (commit 3j, spec §13.3). */
    private double baseSpeedTiles;

    // ── Cheat ───────────────────────────────────────────────────────────

    /** F-key cheat: when true, effective speeds derive from a 2× base. */
    private boolean superSpeed;

    /** I-key cheat: when true, ghost contact and unsafe flashes cannot kill. */
    private boolean invulnerable;

    // ── Appearance ────────────────────────────────────────────────────

    /** Mouth animation frame (0–3), updated each tick (commit 3b uses it). */
    private int animFrame;

    /** Render color — yellow in Stage 1, red in Stage 2+ (spec §4.2). */
    private Color color;

    // ── Construction ──────────────────────────────────────────────────

    /** Create Pac-Man at the default Stage 1 spawn position. */
    public PacMan() {
        this(SPAWN_COL, SPAWN_ROW);
    }

    /** Create Pac-Man at a specific tile. */
    public PacMan(int spawnCol, int spawnRow) {
        this.tileCol = spawnCol;
        this.tileRow = spawnRow;
        this.progress = 0.0;
        this.facing = null;
        this.desired = null;
        this.baseSpeedTiles = BASE_SPEED;
        this.speedTiles = BASE_SPEED;
        this.animFrame = 0;
        this.color = Color.YELLOW;
    }

    // ── Getters ───────────────────────────────────────────────────────

    public int tileCol() { return tileCol; }
    public int tileRow() { return tileRow; }
    public double progress() { return progress; }
    public Direction facing() { return facing; }
    public Direction desired() { return desired; }
    public double speedTiles() { return speedTiles; }
    public double baseSpeedTiles() { return baseSpeedTiles; }

    /** True while the F-key super-speed cheat is active. */
    public boolean superSpeed() { return superSpeed; }

    /** True while the I-key invulnerability cheat is active. */
    public boolean invulnerable() { return invulnerable; }

    /**
     * Cheat (F key): toggle or set the super-speed state. While active,
     * every tick that derives an effective speed should use
     * {@link #superSpeedBase()} instead of the plain base, so the boost
     * survives proximity modulation (spec §13.3).
     */
    public void setSuperSpeed(boolean on) { this.superSpeed = on; }

    /** Base with the cheat multiplier applied (2× when active, else plain base). */
    public double superSpeedBase() {
        return baseSpeedTiles * (superSpeed ? SUPER_SPEED_FACTOR : 1.0);
    }

    /**
     * Cheat (I key): toggle or set invulnerability. While active, ghost
     * contact (Stage 1) and an unsafe Sub-Phase A flash cannot kill Pac-Man.
     */
    public void setInvulnerable(boolean on) { this.invulnerable = on; }
    public int animFrame() { return animFrame; }
    public Color color() { return color; }

    /**
     * True when Pac-Man is near a tile center (within the cornering window).
     * <p>
     * The tolerance (0.1) accounts for variable frame delta-time: at 3 tiles/s,
     * a 20 ms frame advances progress by ~0.06, so after a tile wrap the
     * progress can land up to ~0.1 into the new tile. A tight 0.001 threshold
     * would miss the cornering opportunity for that entire tile.
     */
    public boolean isAtTileCenter() { return progress < 0.1; }

    // ── Setters (called by GameLogic during tick) ─────────────────────

    /** Set the tile anchor (called on tile advance). */
    public void setTile(int col, int row) {
        this.tileCol = col;
        this.tileRow = row;
    }

    /** Set the current movement direction. */
    public void setFacing(Direction d) { this.facing = d; }

    /** Set the buffered player input direction. */
    public void setDesired(Direction d) { this.desired = d; }

    /** Set the sub-tile progress. */
    public void setProgress(double p) { this.progress = p; }

    /**
     * Set the base speed (tiles/sec) — changed in Stage 2 (commit 4a).
     * Also sets the effective speed; proximity modulation (commit 3j)
     * overrides the effective speed each tick from this base.
     */
    public void setSpeedTiles(double s) {
        this.baseSpeedTiles = s;
        this.speedTiles = s;
    }

    /** Set only the effective speed (commit 3j proximity modulation). */
    public void setEffectiveSpeed(double s) { this.speedTiles = s; }

    /** Set mouth animation frame. */
    public void setAnimFrame(int f) { this.animFrame = f; }

    /** Set render color — red in Stage 2 (commit 4a). */
    public void setColor(Color c) { this.color = c; }

    // ── Pixel position (for rendering) ────────────────────────────────

    /**
     * Pixel x-coordinate of Pac-Man's center, given the maze origin.
     * <p>
     * When moving, the position is offset from the tile center by
     * {@code progress * TILE} in the facing direction.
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
     * Pixel y-coordinate of Pac-Man's center, given the maze origin.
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
