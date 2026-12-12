package game;

/**
 * Core game state machine (spec §11.1). Pure logic — no Swing dependency,
 * so it stays unit-testable. Rendering lives in {@code ui/GamePanel}.
 */
public class GameLogic {

    private GameState state;
    private double elapsed;          // total seconds, drives animation timers
    private Direction lastDirection; // remembered input (used from commit 2d)
    private Maze maze;               // tile-grid model (commit 2a), shared by all phases
    private HudModel hud;            // HUD counters + objective (commit 2c, spec §6)

    // ── Commit 2d: debug Pac-Man placeholder (removed in commit 3a) ──────
    private static final double DEBUG_PAC_SPEED = 4.0; // tiles/sec
    private int pacCol;              // tile column of the debug square
    private int pacRow;              // tile row of the debug square
    private Direction pacFacing;     // current movement direction (null = idle)
    private double moveAccum;        // sub-tile movement accumulator

    public GameLogic() {
        reset();
    }

    /** Restores the entire game to its initial TITLE state. */
    public void reset() {
        state = GameState.TITLE;
        elapsed = 0;
        lastDirection = null;
        maze = new Maze(); // fresh maze each run; pellet overlay reset added in 3c
        hud = new HudModel();
        hud.reset();
        // Debug square spawns lower-center (spec §12.1 Pac-Man spawn lane).
        pacCol = 8;
        pacRow = 11;
        pacFacing = null;
        moveAccum = 0;
    }

    /** The maze model, used by both rendering and (later) gameplay logic. */
    public Maze maze() {
        return maze;
    }

    /** The HUD model, read by rendering and (later) updated by gameplay. */
    public HudModel hud() {
        return hud;
    }

    /** Advance by dt seconds. */
    public void tick(double dt) {
        elapsed += dt;
        if (state == GameState.STAGE1) {
            tickDebugPacman(dt);
        }
        // Per-phase gameplay timers (fear, guilt, sub-phase clocks) update hud
        // here in later commits.
    }

    /**
     * Commit 2d: step the debug yellow square one tile at a time in
     * {@code pacFacing}, blocked by walls. Replaced by the smooth
     * {@code Pacman} entity in commit 3a.
     */
    private void tickDebugPacman(double dt) {
        if (pacFacing == null) return;
        moveAccum += DEBUG_PAC_SPEED * dt;
        while (moveAccum >= 1.0) {
            if (maze.canMove(pacCol, pacRow, pacFacing)) {
                switch (pacFacing) {
                    case UP:    pacRow--; break;
                    case DOWN:  pacRow++; break;
                    case LEFT:  pacCol--; break;
                    case RIGHT: pacCol++; break;
                }
                moveAccum -= 1.0;
            } else {
                moveAccum = 0; // blocked by wall — wait for new input
                return;
            }
        }
    }

    /** Debug square tile position (commit 2d, for rendering only). */
    public int pacCol() { return pacCol; }
    public int pacRow() { return pacRow; }

    /** TITLE -> STAGE1 on any key (spec §10). */
    public void handleStart() {
        if (state == GameState.TITLE) {
            state = GameState.STAGE1;
            hud.objective = "Collect all pellets"; // set in commit 2c; refined in 3i
        }
    }

    public void handleDirection(Direction dir) {
        lastDirection = dir;
        pacFacing = dir; // commit 2d: debug square follows latest input
    }

    /** R key from any state: full reset back to TITLE (spec §18). */
    public void handleRestart() {
        reset();
    }

    public GameState state() {
        return state;
    }

    /** Directly set state (for testing and debug forcing). */
    public void setState(GameState s) {
        this.state = s;
    }

    public double elapsed() {
        return elapsed;
    }

    public Direction lastDirection() {
        return lastDirection;
    }
}
