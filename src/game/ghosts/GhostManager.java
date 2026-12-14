package game.ghosts;

import game.Direction;
import game.Maze;
import game.Point;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Manages the list of ghosts (Plan.md commit 3d, spec §3.2).
 * <p>
 * Pure game logic — no Swing dependency.
 * <p>
 * Ghosts pass freely through one another (spec §3.2 / §18):
 * no ghost–ghost collision is ever tested.
 * <p>
 * Commit 3d: spawn + rendering access. Commit 3f: Hunter AI.
 * Commit 3g: Ambusher AI. Patroller (3h) remains static until its commit.
 */
public class GhostManager {

    /**
     * Number of tiles the Ambusher projects ahead of Pac-Man along his
     * facing direction (spec §3.3, Plan commit 3g). Tunable constant.
     */
    public static final int AMBUSHER_LOOKAHEAD = 3;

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
     * Commit 3f: HUNTER AI. Commit 3g: AMBUSHER AI.
     * PATROLLER remains a static placeholder until commit 3h.
     *
     * @param dt     elapsed seconds
     * @param maze   maze model (for wall checks + pathfinding)
     * @param pacCol Pac-Man's current tile column (for AI targeting)
     * @param pacRow Pac-Man's current tile row
     * @param pacFacing Pac-Man's current facing (for Ambusher prediction, commit 3g)
     */
    public void updateAll(double dt, Maze maze, int pacCol, int pacRow, game.Direction pacFacing) {
        this.mazeRef = maze;
        Point pac = new Point(pacCol, pacRow);
        for (Ghost g : ghosts) {
            if (!g.alive() || !g.moving()) continue;
            switch (g.behavior()) {
                case HUNTER:
                    tickHunter(g, dt, maze, pac);
                    break;
                case AMBUSHER:
                    tickAmbusher(g, dt, maze, pac, pacFacing);
                    break;
                case PATROLLER:
                    // commit 3h: no movement yet.
                    break;
            }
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
}
