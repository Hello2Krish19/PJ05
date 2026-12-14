package game;

import game.pacman.PacMan;
import game.ghosts.Ghost;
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

    // ── Commit 3i: Stage 1 fear + death (spec §14.1 / §3.4) ────────────
    /** Base fear rate (fear units/sec at proximity 1); tunable (spec §14.1). */
    private static final double BASE_FEAR_RATE = 15.0;
    /**
     * Continuous fear accumulator (spec §14.1). Unbounded above (commit 3j);
     * Stage 2 converts it to a total to be divided across the nine ghosts.
     */
    private double fearValue;

    // ── Commit 3j: proximity speed modulation (spec §13.3) ─────────────
    /** Max Pac-Man speed-up factor at zero ghost distance (spec §13.3). */
    private static final double PAC_BOOST = 1.0;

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
        fearValue = 0; // commit 3i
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
            tickStage1(dt);
        }
        // STAGE2 / Final Sequence ticks arrive in Phases 4–5.
    }

    /**
     * Commit 3i: one full Stage 1 tick (spec §11.4 ordering):
     * update positions → update fear HUD → check collision → phase transition.
     * <p>
     * Commit 3j: before moving, both sides' effective speeds are derived
     * from the distance to the nearest alive ghost (spec §13.3) — Pac-Man
     * speeds up, ghosts slow down.
     */
    private void tickStage1(double dt) {
        applyProximitySpeeds();
        tickPacMan(dt);
        ghosts.updateAll(dt, maze, pacMan.tileCol(), pacMan.tileRow(), pacMan.facing(),
                pacMan.pixelX(0), pacMan.pixelY(0));
        tickFear(dt);
        if (checkGhostCollision()) {
            state = GameState.DEATH; // spec §3.4: ghost contact kills Pac-Man
            return;
        }
        tickPellets(); // spec §3.5: all pellets collected → STAGE2
    }

    /**
     * Commit 3j (spec §13.3): derive Pac-Man's effective speed from the
     * distance to the nearest alive ghost:
     * <pre>
     *   pacSpeed = base × (1 + PAC_BOOST / (1 + d))      (d in tile units)
     * </pre>
     * Pac-Man is at base speed when no ghost is close and up to
     * {@code base × (1 + PAC_BOOST)} (2× by default) when a ghost is on top of
     * him. Ghosts get the mirror-image slowdown in
     * {@code GhostManager.updateAll} (spec §13.3). Re-applied each tick so the
     * speed tracks live positions; the base is never mutated, so Stage 2
     * kill-scaling (spec §13.2) still operates on a clean base.
     */
    private void applyProximitySpeeds() {
        double d = nearestGhostDist();
        if (d < Double.MAX_VALUE) {
            pacMan.setEffectiveSpeed(pacMan.baseSpeedTiles() * (1.0 + PAC_BOOST / (1.0 + d)));
        } else {
            pacMan.setEffectiveSpeed(pacMan.baseSpeedTiles());
        }
    }

    /**
     * Euclidean tile-unit distance from Pac-Man to the nearest alive ghost,
     * or {@code Double.MAX_VALUE} when no ghost is alive. Shared by
     * {@link #applyProximitySpeeds()} (commit 3j) and {@link #tickFear}
     * (commit 3i, spec §14.1).
     */
    private double nearestGhostDist() {
        double minDist = Double.MAX_VALUE;
        double px = pacMan.pixelX(0), py = pacMan.pixelY(0);
        for (Ghost g : ghosts.ghosts()) {
            if (!g.alive()) continue;
            double dx = px - g.pixelX(0);
            double dy = py - g.pixelY(0);
            double d = Math.sqrt(dx * dx + dy * dy) / Maze.TILE;
            if (d < minDist) minDist = d;
        }
        return minDist;
    }

    /**
     * Commit 3i: Stage 1 fear (spec §14.1). Fear rises in inverse proportion to
     * the distance to the nearest alive ghost:
     * <pre>
     *   proximity = 1 / (1 + distToNearestGhost)
     *   fear     += proximity * BASE_FEAR_RATE * dt
     * </pre>
     * Commit 3j: fear is **unbounded** above (spec §14.1) — no 0–100 cap.
     * The value carried into Stage 2 is divided evenly across the nine
     * ghosts (spec §14.2), so a full playthrough of Stage 1 ends Stage 2 at
     * exactly 0 after all kills. A {@code double} accumulator
     * ({@link #fearValue}) carries the fractional part so small per-frame
     * increments are not lost to int truncation.
     */
    private void tickFear(double dt) {
        double minDist = nearestGhostDist();
        if (minDist == Double.MAX_VALUE) return; // no alive ghosts
        double proximity = 1.0 / (1.0 + minDist);
        fearValue += proximity * BASE_FEAR_RATE * dt;
        if (fearValue < 0) fearValue = 0;
        hud.fear = (int) fearValue;
    }

    /**
     * Commit 3i: Stage 1 death condition (spec §3.4). Returns true when
     * Pac-Man's bounding box overlaps any alive ghost's bounding box.
     * <p>
     * Box sizes match the rendered sprite sizes (commits 3b/3d): Pac-Man and a
     * normal ghost are {@code TILE - 4} px, a small ghost {@code TILE - 10} px.
     * Overlap is tested as axis-aligned bounding-box intersection, so two
     * entities a full tile apart (26 px center-to-center) do NOT collide
     * (26 > 22 = combined half-widths), while co-located ones do.
     */
    private boolean checkGhostCollision() {
        double pacHalf = (Maze.TILE - 4) / 2.0;
        double px = pacMan.pixelX(0), py = pacMan.pixelY(0);
        for (Ghost g : ghosts.ghosts()) {
            if (!g.alive()) continue;
            double gSize = g.small() ? (Maze.TILE - 10) : (Maze.TILE - 4);
            double gHalf = gSize / 2.0;
            double dx = px - g.pixelX(0);
            double dy = py - g.pixelY(0);
            if (Math.abs(dx) < (pacHalf + gHalf)
                    && Math.abs(dy) < (pacHalf + gHalf)) {
                return true;
            }
        }
        return false;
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
            hud.objective = "Collect all pellets"; // commit 3i (spec §6.3)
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
