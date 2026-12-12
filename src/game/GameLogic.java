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

    public GameLogic() {
        reset();
    }

    /** Restores the entire game to its initial TITLE state. */
    public void reset() {
        state = GameState.TITLE;
        elapsed = 0;
        lastDirection = null;
        maze = new Maze(); // fresh maze each run; pellet overlay reset added in 3c
    }

    /** The maze model, used by both rendering and (later) gameplay logic. */
    public Maze maze() {
        return maze;
    }

    /** Advance by dt seconds. Currently only the animation clock. */
    public void tick(double dt) {
        elapsed += dt;
    }

    /** TITLE -> STAGE1 on any key (spec §10). */
    public void handleStart() {
        if (state == GameState.TITLE) {
            state = GameState.STAGE1;
        }
    }

    public void handleDirection(Direction dir) {
        lastDirection = dir;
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
