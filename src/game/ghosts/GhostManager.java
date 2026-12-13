package game.ghosts;

import game.Maze;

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
 * In commit 3d the manager spawns ghosts and provides access for rendering.
 * Ghost AI movement (Hunter/Ambusher/Patroller) arrives in commits 3f–3h.
 */
public class GhostManager {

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
        ghosts.add(new Ghost(0, 5, 1, new Color(0xff0000), Ghost.Behavior.HUNTER,    speed));
        ghosts.add(new Ghost(1, 8, 1, new Color(0xffb8ff), Ghost.Behavior.AMBUSHER,  speed));
        ghosts.add(new Ghost(2, 11, 1, new Color(0x00ffff), Ghost.Behavior.PATROLLER, speed));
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

    // ── Update (stubs for commit 3d; real AI in 3f–3h) ──────────────

    /**
     * Update all ghosts by dt seconds.
     * <p>
     * In commit 3d this is a no-op for movement (ghosts are static placeholders).
     * Commits 3f–3h will implement Hunter/Ambusher/Patroller AI here.
     *
     * @param dt     elapsed seconds
     * @param maze   maze model (for wall checks)
     * @param pacCol Pac-Man's current tile column (for AI targeting)
     * @param pacRow Pac-Man's current tile row
     * @param pacFacing Pac-Man's current facing (for Ambusher prediction)
     */
    public void updateAll(double dt, Maze maze, int pacCol, int pacRow, game.Direction pacFacing) {
        // Commit 3d: ghosts are static placeholders.
        // Commit 3f–3h: implement per-behavior movement here.
    }
}
