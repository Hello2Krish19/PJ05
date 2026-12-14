package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Sub-phase state machine for the Final Sequence (Plan.md commit 5b,
 * spec §5.2). Pure game logic — no Swing dependency.
 * <p>
 * Sub-Phase A runs three 10-second rounds. In each round:
 * <ol>
 *   <li>A random <em>maze corner</em> floor tile is chosen as the safe
 *       square (user-directed change to spec §5.2/§18: still a new random
 *       position each round, but always one of the four corners).</li>
 *   <li>Pac-Man must be on that tile when the round timer expires.</li>
 *   <li>At expiry: white flash ~1 s. If Pac-Man is not on the safe
 *       tile when the flash fires → DEATH (spec §16 test 9).</li>
 *   <li>After the flash, the next round begins automatically with a
 *       fresh safe square.</li>
 * </ol>
 * After the third round's flash completes → caller transitions to
 * SUB_PHASE_B (commit 5c).
 */
public class FinalSequence {

    /** Total rounds in Sub-Phase A (spec §5.2). */
    public static final int TOTAL_ROUNDS = 3;

    /** Duration of each round in seconds (spec §5.2). */
    public static final double ROUND_DURATION = 10.0;

    /** Flash overlay duration in seconds (spec §18: "~1 second"). */
    public static final double FLASH_DURATION = 1.0;

    /** Flash state: no flash in progress. */
    public static final int FLASH_NONE = 0;
    /** Flash state: white overlay active, safe tile spared. */
    public static final int FLASH_ACTIVE = 1;

    // ── tick() outcome codes ────────────────────────────────────────────

    /** Still in round / flash, nothing happened. */
    public static final int OUTCOME_CONTINUE = 0;
    /** Flash fired this tick; Pac-Man survived. */
    public static final int OUTCOME_FLASH_FIRED = 1;
    /** Flash fired this tick; Pac-Man was not on the safe tile → DEATH. */
    public static final int OUTCOME_DEATH = 2;
    /** All three rounds survived → caller enters SUB_PHASE_B. */
    public static final int OUTCOME_ALL_ROUNDS_DONE = 3;

    // ── Bound dependencies (set via {@link #bind}) ─────────────────────

    private Maze maze;
    private Random rng;

    /** Floor corner tiles (inset by 1 from the wall border); empty = fall back to any floor. */
    private List<Point> corners = new ArrayList<>();

    // ── Instance fields ──────────────────────────────────────────────────

    /** 1-based round number (1–3). 0 = not started. */
    private int round = 0;

    /** Safe-square tile for the current round (null before start). */
    private Point safeSquare;

    /** Accumulated seconds elapsed in the current round (0 → ROUND_DURATION). */
    private double roundTimer;

    /** FLASH_NONE or FLASH_ACTIVE. */
    private int flashState = FLASH_NONE;

    /** Seconds remaining in the active flash. */
    private double flashTimer;

    // ── Accessors ─────────────────────────────────────────────────────────

    /** 1-based round number; 0 if not yet started. */
    public int round() { return round; }

    /** Current safe-square tile (null before a round begins). */
    public Point safeSquare() { return safeSquare; }

    /** Seconds elapsed in the current round (0 to ROUND_DURATION). */
    public double roundTimer() { return roundTimer; }

    /** True while the white flash overlay is visible. */
    public boolean isFlashing() { return flashState == FLASH_ACTIVE; }

    /** Seconds remaining in the flash (0 when FLASH_NONE). */
    public double flashRemaining() { return flashTimer; }

    /** FLASH_NONE or FLASH_ACTIVE. */
    public int flashState() { return flashState; }

    /**
     * True when Pac-Man's current tile matches the safe-square tile.
     */
    public boolean isOnSafeSquare(int pacCol, int pacRow) {
        return safeSquare != null
                && safeSquare.col == pacCol
                && safeSquare.row == pacRow;
    }

    // ── Round lifecycle ───────────────────────────────────────────────────

    /**
     * Bind the maze and RNG needed to roll safe squares.
     * Called by GameLogic on entering Sub-Phase A. Also collects the
     * maze's floor corner tiles (one inset from the wall border).
     */
    public void bind(Maze maze, Random rng) {
        this.maze = maze;
        this.rng = rng;
        corners.clear();
        int[] cols = { 1, maze.cols() - 2 };
        int[] rows = { 1, maze.rows() - 2 };
        for (int r : rows) {
            for (int c : cols) {
                if (maze.isFloor(c, r)) {
                    corners.add(new Point(c, r));
                }
            }
        }
    }

    /**
     * Begin the next round. Chooses a fresh random safe square from the
     * maze's floor corners (falls back to any floor tile if the maze has
     * none) and resets the round timer / flash state.
     */
    public void nextRound() {
        round++;
        safeSquare = corners.isEmpty()
                ? maze.randomFloorTile(rng)
                : corners.get(rng.nextInt(corners.size()));
        roundTimer = 0.0;
        flashState = FLASH_NONE;
        flashTimer = 0.0;
    }

    /**
     * Advance the sub-phase by dt seconds.
     *
     * @param dt     seconds to advance
     * @param pacCol Pac-Man's current tile column
     * @param pacRow Pac-Man's current tile row
     * @return one of the {@code OUTCOME_*} codes (see class docs)
     */
    public int tick(double dt, int pacCol, int pacRow) {
        if (round == 0) return OUTCOME_CONTINUE; // not started

        // If a flash is still active, count it down.
        if (flashState == FLASH_ACTIVE) {
            flashTimer -= dt;
            if (flashTimer <= 0.0) {
                flashTimer = 0.0;
                flashState = FLASH_NONE;
                if (round >= TOTAL_ROUNDS) {
                    return OUTCOME_ALL_ROUNDS_DONE;
                }
                nextRound(); // fresh safe square for the next round
                return OUTCOME_CONTINUE;
            }
            return OUTCOME_CONTINUE; // still flashing
        }

        // Advance the round timer.
        roundTimer += dt;

        if (roundTimer >= ROUND_DURATION) {
            // Flash fires: evaluate Pac-Man's position (spec §16 test 9).
            flashState = FLASH_ACTIVE;
            flashTimer = FLASH_DURATION;
            return isOnSafeSquare(pacCol, pacRow)
                    ? OUTCOME_FLASH_FIRED
                    : OUTCOME_DEATH;
        }

        return OUTCOME_CONTINUE;
    }

    /** Reset all state (called from GameLogic.reset()). */
    public void reset() {
        round = 0;
        safeSquare = null;
        roundTimer = 0.0;
        flashState = FLASH_NONE;
        flashTimer = 0.0;
    }
}
