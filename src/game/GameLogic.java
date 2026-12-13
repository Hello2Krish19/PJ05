package game;

import game.pacman.PacMan;
import game.ghosts.GhostManager;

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

    // ── Commit 3a: real Pac-Man entity (replaces debug placeholder) ─────
    private PacMan pacMan;

    // ── Commit 3d: ghost trio (Hunter/Ambusher/Patroller, spec §3.2) ────
    private GhostManager ghosts;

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
        pacMan = new PacMan(); // spawns at (8, 11) — lower-center (spec §12.1)
        ghosts = new GhostManager();
        ghosts.spawnStage1Ghosts(); // 3 ghosts in upper-center (spec §12.1)
    }

    /** The maze model, used by both rendering and (later) gameplay logic. */
    public Maze maze() {
        return maze;
    }

    /** The HUD model, read by rendering and (later) updated by gameplay. */
    public HudModel hud() {
        return hud;
    }

    /** The Pac-Man entity, read by rendering and updated during tick. */
    public PacMan pacMan() {
        return pacMan;
    }

    /** The ghost manager, read by rendering and updated during tick (commit 3d). */
    public GhostManager ghosts() {
        return ghosts;
    }

    /** Advance by dt seconds. */
    public void tick(double dt) {
        elapsed += dt;
        if (state == GameState.STAGE1) {
            tickPacMan(dt);
            tickPellets();
            // Commit 3f: Hunter AI active; Ambusher (3g) / Patroller (3h) still static.
            ghosts.updateAll(dt, maze,
                    pacMan.tileCol(), pacMan.tileRow(), pacMan.facing());
        }
        // Per-phase gameplay timers (fear, guilt, sub-phase clocks) update hud
        // here in later commits.
    }

    /**
     * Commit 3c: check if Pac-Man is centered on a pellet tile and collect it.
     * (spec §3.2, §3.5)
     * <p>
     * A pellet is collected when Pac-Man is at or near a tile center
     * (progress < 0.1) and the tile has a pellet.
     */
    private void tickPellets() {
        if (pacMan.isAtTileCenter() && maze.hasPellet(pacMan.tileCol(), pacMan.tileRow())) {
            maze.removePellet(pacMan.tileCol(), pacMan.tileRow());
            hud.pellets++;
            // STAGE1 completion: all pellets collected → STAGE2 (spec §3.5)
            if (maze.pelletCount() == 0) {
                state = GameState.STAGE2; // stub; real handoff in Phase 4
            }
        }
    }

    /**
     * Commit 3a: smooth sub-tile Pac-Man movement (spec §8 / §13.1).
     * <p>
     * Movement model:
     * - {@code progress} ∈ [0, 1): fraction of the way from the current tile
     *   center toward the next tile in the {@code facing} direction.
     * - Each tick adds {@code speed * dt} to progress.
     * - When progress ≥ 1.0, snap to the next tile (progress -= 1.0).
     * - If the next tile is a wall, stop at the tile center (progress = 0).
     * <p>
     * Cornering (spec §8):
     * - At a tile center (progress == 0), if {@code desired} is set and open,
     *   switch {@code facing} to {@code desired}.
     * - Reversal (desired opposite of facing) is handled immediately with a
     *   seamless position remap.
     */
    private void tickPacMan(double dt) {
        Direction facing = pacMan.facing();
        Direction desired = pacMan.desired();

        // ── Handle reversal (opposite direction) immediately ────────────
        if (facing != null && desired != null && isOpposite(desired, facing)) {
            // Remap: the tile we were moving toward becomes our new anchor.
            int nc = pacMan.tileCol();
            int nr = pacMan.tileRow();
            switch (facing) {
                case RIGHT: nc++; break;
                case LEFT:  nc--; break;
                case DOWN:  nr++; break;
                case UP:    nr--; break;
            }
            pacMan.setTile(nc, nr);
            pacMan.setProgress(1.0 - pacMan.progress());
            pacMan.setFacing(desired);
            facing = desired;
            // Fall through to movement below (we may now be at a tile center
            // or mid-segment in the new direction).
        }

        // ── Cornering: at tile center, switch to desired if open ────────
        if (pacMan.isAtTileCenter() && desired != null && facing != null
                && !desired.equals(facing)) {
            if (maze.canMove(pacMan.tileCol(), pacMan.tileRow(), desired)) {
                pacMan.setFacing(desired);
                facing = desired;
            }
        }

        // ── Start moving if stopped and a direction is desired ──────────
        if (facing == null && desired != null) {
            if (maze.canMove(pacMan.tileCol(), pacMan.tileRow(), desired)) {
                pacMan.setFacing(desired);
                facing = desired;
            }
        }

        if (facing == null) return;

        // ── If at tile center, verify we can move before advancing ──────
        if (pacMan.isAtTileCenter()) {
            if (!maze.canMove(pacMan.tileCol(), pacMan.tileRow(), facing)) {
                pacMan.setFacing(null);
                return;
            }
        }

        // ── Advance along facing ────────────────────────────────────────
        double newProgress = pacMan.progress() + pacMan.speedTiles() * dt;

        while (newProgress >= 1.0) {
            // Snap to next tile.
            int nc = pacMan.tileCol();
            int nr = pacMan.tileRow();
            switch (facing) {
                case UP:    nr--; break;
                case DOWN:  nr++; break;
                case LEFT:  nc--; break;
                case RIGHT: nc++; break;
            }
            pacMan.setTile(nc, nr);
            newProgress -= 1.0;

            // Cornering at tile center: if the player has a desired
            // perpendicular direction that is open from this tile,
            // switch to it immediately (spec §8).
            if (desired != null && !desired.equals(facing)
                    && maze.canMove(nc, nr, desired)) {
                pacMan.setFacing(desired);
                facing = desired;
            }

            // Check if we can continue from the new tile.
            if (!maze.canMove(nc, nr, facing)) {
                newProgress = 0.0;
                pacMan.setFacing(null);
                break;
            }
        }

        pacMan.setProgress(newProgress);

        // ── Animation frame (commit 3b will use for mouth) ─────────────
        pacMan.setAnimFrame((int) (elapsed * 8) % 4);
    }

    /** Returns true if {@code a} is the exact opposite of {@code b}. */
    private static boolean isOpposite(Direction a, Direction b) {
        return (a == Direction.UP && b == Direction.DOWN)
            || (a == Direction.DOWN && b == Direction.UP)
            || (a == Direction.LEFT && b == Direction.RIGHT)
            || (a == Direction.RIGHT && b == Direction.LEFT);
    }

    /** TITLE -> STAGE1 on any key (spec §10). */
    public void handleStart() {
        if (state == GameState.TITLE) {
            state = GameState.STAGE1;
            hud.objective = "Collect all pellets"; // set in commit 2c; refined in 3i
        }
    }

    public void handleDirection(Direction dir) {
        lastDirection = dir;
        pacMan.setDesired(dir);
        // If Pac-Man is stopped, start moving immediately if the direction is open.
        if (pacMan.facing() == null && maze.canMove(pacMan.tileCol(), pacMan.tileRow(), dir)) {
            pacMan.setFacing(dir);
        }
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
