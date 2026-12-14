package game;

import game.pacman.PacMan;
import game.ghosts.Ghost;
import game.ghosts.GhostManager;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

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
    /**
     * Pac-Man speed factor when a ghost is far away (spec §13.3, revised).
     * Pac-Man is deliberately slower than his base when the ghosts are
     * distant; the factor rises as the nearest ghost closes in.
     */
    private static final double PAC_FAR_FACTOR = 0.5;
    /**
     * Pac-Man speed factor when a ghost is on top of him (spec §13.3,
     * revised). Deliberately faster than the old 2× ceiling so close-range
     * chases end in a decisive surge.
     */
    private static final double PAC_NEAR_FACTOR = 3.0;

    // ── Commit 4c: Stage 2 kill / activation / scaling (spec §4.4, §13.2, §14.2) ──
    /** Initial Stage 2 ghost base speed (spec §13.1). */
    private static final double STAGE2_GHOST_BASE = 1.5;
    /**
     * Speed increment per kill (spec §13.2). Chosen so that after 8 kills
     * (the maximum before the last ghost is killed):
     *   1.5 + 8 × 0.36 = 4.38  <  pacMan base 4.5 − 0.1 = 4.4  (cap respected).
     */
    private static final double STAGE2_SPEED_INCREMENT = 0.36;
    /** Total ghosts in Stage 2; fear denominator (spec §14.2). */
    private static final int TOTAL_STAGE2_GHOSTS = 9;

    /**
     * Ordered list of tile positions where each Stage 2 ghost was killed
     * (spec §4.4.4, §5.4.2 — used by the ending reveal in Phase 5).
     */
    private final List<Point> deathPositions = new ArrayList<>();

    /**
     * Unbounded fear value captured at the start of Stage 2 (commit 3j / spec §14.2).
     * Each kill drops {@code totalFearAtStageStart / TOTAL_STAGE2_GHOSTS} from the
     * running fear, so all nine kills bring fear to exactly 0.
     */
    private double totalFearAtStageStart;

    /** Number of ghosts killed in the current Stage 2 run (resets on entry). */
    private int stage2Kills;

    // ── Commit 4d: Stage 2 completion → 5 s wait → MONSTER_REVEAL (spec §4.5, §3.6) ──
    /** Wait duration before the monster reveal advances (spec §4.5). */
    private static final double MONSTER_REVEAL_WAIT = 5.0;
    /** Elapsed time at which the 5-second reveal wait began. */
    private double monsterRevealStart;
    /**
     * Stage 1's pellet total, captured when Stage 2 ends (spec §3.6).
     * Sub-Phase B restores exactly this many pellets.
     */
    private int totalPelletsCollected;

    // ── Commit 5c: Sub-Phase B pellet restoration (spec §5.3) ───────────
    /**
     * Floor tiles on which a restored pellet has been dropped (spec §5.3).
     * Membership is the duplicate guard: re-entering a tile in the set is a
     * no-op (spec §16 test 10). Cleared on entry and on reset.
     */
    private final Set<Point> restoredPellets = new HashSet<>();

    // ── Commit 5b: Sub-Phase A safe-square survival (spec §5.2) ─────────
    /** Sub-Phase A state machine (rounds, safe square, flash). */
    private final FinalSequence finalSeq = new FinalSequence();
    /**
     * Fear rate for the entire Final Sequence (spec §14.3): a constant
     * 10 units per second, regardless of ghost proximity.
     */
    private static final double FINAL_SEQ_FEAR_RATE = 10.0;
    /** RNG for random safe-square placement (spec §5.2 / §18). */
    private final Random rng = new Random();

    // ── Commit 5d: Sub-Phase C guilt countdown + ending reveal (spec §5.4, §15) ──
    /** Sub-Phase C countdown duration (spec §5.4). */
    private static final double SUB_PHASE_C_DURATION = 10.0;
    /**
     * Guilt base rate (spec §15.1): {@code guilt(t) = GUILT_BASE_RATE × t²}
     * → 5 × 100 = 500 at the 10 s end.
     */
    private static final double GUILT_BASE_RATE = 5.0;
    /** Elapsed time at which Sub-Phase C began. */
    private double subPhaseCStart;
    /** Elapsed time at which the ending reveal (ENDING) began. */
    private double endingStart;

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
        deathPositions.clear(); // commit 4c
        totalFearAtStageStart = 0; // commit 4c
        stage2Kills = 0; // commit 4c
        monsterRevealStart = 0; // commit 4d
        totalPelletsCollected = 0; // commit 4d
        finalSeq.reset(); // commit 5b
        restoredPellets.clear(); // commit 5c
        subPhaseCStart = 0; // commit 5d
        endingStart = 0; // commit 5d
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
        } else if (state == GameState.STAGE2) {
            tickStage2(dt);
        } else if (state == GameState.MONSTER_REVEAL) {
            tickMonsterReveal(dt);
        } else if (state == GameState.SUB_PHASE_A) {
            tickSubPhaseA(dt);
        } else if (state == GameState.SUB_PHASE_B) {
            tickSubPhaseB(dt);
        } else if (state == GameState.SUB_PHASE_C) {
            tickSubPhaseC(dt);
        } else if (state == GameState.ENDING) {
            tickEnding(dt);
        }
    }

    /**
     * Commit 4c (spec §4.4, §13.2, §14.2): full Stage 2 tick.
     * <p>
     * Idle Phase (before first kill): all ghosts have {@code moving=false},
     * so {@code updateAll} skips them — only Pac-Man moves.
     * <p>
     * Active Phase (after first kill): all survivors have {@code moving=true}
     * and run their group's AI behavior (HUNTER / AMBUSHER / PATROLLER).
     * Proximity modulation (§13.3) applies to both sides each tick.
     * <p>
     * Fear does not rise in Stage 2 (spec §14.2); it only drops on kills.
     * Pac-Man cannot die in Stage 2 (spec §4.6).
     */
    private void tickStage2(double dt) {
        applyProximitySpeeds();
        tickPacMan(dt);
        ghosts.updateAll(dt, maze,
                pacMan.tileCol(), pacMan.tileRow(), pacMan.facing(),
                pacMan.pixelX(0), pacMan.pixelY(0));
        checkStage2Kills();
    }

    /**
     * Commit 4c (spec §4.4.4): check for Pac-Man–ghost overlap in Stage 2.
     * Overlapping ghosts are permanently removed (not Pac-Man, per §4.6).
     * Uses the same AABB box sizes as Stage 1 collision (commits 3i/3b/3d).
     */
    private void checkStage2Kills() {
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
                killGhost(g);
            }
        }
        // Commit 4d (spec §4.5): all nine killed → 5-second wait, then the reveal.
        if (stage2Kills >= TOTAL_STAGE2_GHOSTS) {
            beginMonsterReveal();
        }
    }

    /**
     * Commit 4d (spec §4.5): begin the monster-reveal wait. Captures Stage 1's
     * pellet total for Sub-Phase B (spec §3.6) and freezes Pac-Man's movement
     * state so the 5 seconds play as a held beat.
     */
    private void beginMonsterReveal() {
        state = GameState.MONSTER_REVEAL;
        monsterRevealStart = elapsed;
        totalPelletsCollected = hud.pellets;
        pacMan.setFacing(null);
        pacMan.setDesired(null);
    }

    /**
     * Commit 4d (spec §4.5): the 5-second MONSTER_REVEAL hold. Nothing moves
     * during the wait (all ghosts dead; Pac-Man frozen). When the wait
     * completes, Pac-Man is parked at his spawn point and the game enters
     * Sub-Phase A (the actual reveal render is commit 5a).
     */
    private void tickMonsterReveal(double dt) {
        if (elapsed - monsterRevealStart >= MONSTER_REVEAL_WAIT) {
            parkPacAtSpawn();
            beginSubPhaseA(); // commit 5b: start round 1 of safe-square survival
        }
    }

    /**
     * Park Pac-Man at the lower-center spawn, stopped (used at the end of
     * the MONSTER_REVEAL hold so Sub-Phase A begins from a known position).
     */
    private void parkPacAtSpawn() {
        pacMan.setTile(PacMan.SPAWN_COL, PacMan.SPAWN_ROW);
        pacMan.setProgress(0.0);
        pacMan.setFacing(null);
        pacMan.setDesired(null);
    }

    /**
     * Commit 5b (spec §5.2): enter Sub-Phase A — safe-square survival.
     * Pac-Man stays at the spawn tile where the reveal hold parked him;
     * he can move freely from here. Bound the RNG/maze to the sub-phase
     * machine and start round 1.
     */
    private void beginSubPhaseA() {
        state = GameState.SUB_PHASE_A;
        hud.objective = "Reach the safe square before the flash."; // spec §5.2
        finalSeq.bind(maze, rng);
        finalSeq.nextRound(); // round 1, fresh random safe square
    }

    /**
     * Commit 5b (spec §5.2, §14.3): one Sub-Phase A tick.
     * <p>
     * Order (spec §11.4): input → update positions → collisions →
     * HUD values → phase transitions.
     * <ol>
     *   <li>Pac-Man moves (full base speed — no ghosts alive, so
     *       {@code applyProximitySpeeds} would be a no-op anyway).</li>
     *   <li>Fear rises at a constant 10/s (spec §14.3).</li>
     *   <li>The sub-phase machine advances: round timer → flash fire
     *       (DEATH if Pac-Man is not on the safe tile) → next round →
     *       after round 3's flash, enter SUB_PHASE_B (commit 5c).</li>
     * </ol>
     */
    private void tickSubPhaseA(double dt) {
        // Pac-Man keeps his Stage 2 speed (red, 4.5 base) — no ghosts to
        // modulate against (applyProximitySpeeds only runs in Stage 1/2).
        // The F-key cheat (2× base) is applied here explicitly.
        pacMan.setEffectiveSpeed(pacMan.superSpeedBase());
        tickPacMan(dt);

        // Fear: constant 10/s through the Final Sequence (spec §14.3).
        fearValue += FINAL_SEQ_FEAR_RATE * dt;
        if (fearValue < 0) fearValue = 0;
        hud.fear = (int) fearValue;

        // Advance the round/flash state machine.
        int outcome = finalSeq.tick(dt, pacMan.tileCol(), pacMan.tileRow());
        switch (outcome) {
            case FinalSequence.OUTCOME_DEATH:
                if (pacMan.invulnerable()) return; // I-key cheat: survive the flash
                state = GameState.DEATH; // spec §16 test 9
                return;
            case FinalSequence.OUTCOME_ALL_ROUNDS_DONE:
                // 5c: SUB_PHASE_B; parked here for now via the skip route.
                beginSubPhaseB();
                return;
            default:
                break; // OUTCOME_CONTINUE / OUTCOME_FLASH_FIRED: nothing else to do
        }
    }

    /**
     * Commit 5c (spec §5.3): enter Sub-Phase B — pellet restoration.
     * <p>
     * The {@code Pellets} counter is reset to Stage 1's total
     * ({@link #totalPelletsCollected}) and decreases as Pac-Man walks the
     * maze, re-lighting a pellet on each new floor tile he visits. No
     * ghosts are present (spec §18) and the maze is unchanged (spec §12.3).
     * Pac-Man is not re-parked: he continues from wherever Sub-Phase A
     * left him.
     */
    private void beginSubPhaseB() {
        state = GameState.SUB_PHASE_B;
        restoredPellets.clear(); // fresh run of the restoration walk
        hud.pellets = totalPelletsCollected; // counter drops back to the total
        hud.objective = "Restore the pellets."; // spec §5.3
    }

    /**
     * Commit 5c (spec §5.3, §14.3, §16 tests 10/11): one Sub-Phase B tick.
     * <ol>
     *   <li>Pac-Man moves (full Stage 2 speed; no ghosts to modulate).</li>
     *   <li>Fear rises at the constant Final Sequence rate (10/s).</li>
     *   <li>Restoration check: when Pac-Man is at a tile center on a floor
     *       tile, the first time ({@code restoredPellets.add} succeeds) a
     *       pellet is "dropped" there and the counter decrements.
     *       Re-entries are no-ops (spec §16 test 10).</li>
     *   <li>Completion: restored count == Stage 1 total → SUB_PHASE_C
     *       (spec §10 / §16 test 11).</li>
     * </ol>
     */
    private void tickSubPhaseB(double dt) {
        // No ghosts to modulate against; keep the current base (with the
        // F-key cheat, if active) as the effective speed.
        pacMan.setEffectiveSpeed(pacMan.superSpeedBase());
        tickPacMan(dt);

        // Fear: constant 10/s through the Final Sequence (spec §14.3).
        fearValue += FINAL_SEQ_FEAR_RATE * dt;
        if (fearValue < 0) fearValue = 0;
        hud.fear = (int) fearValue;

        // Restore a pellet the first time Pac-Man reaches a floor tile
        // center. Set membership doubles as the no-duplicates guard.
        int col = pacMan.tileCol();
        int row = pacMan.tileRow();
        if (pacMan.isAtTileCenter() && maze.isFloor(col, row)
                && restoredPellets.add(new Point(col, row))) {
            hud.pellets--;
        }

        // All Stage 1 pellets restored → Sub-Phase C (spec §10).
        if (restoredPellets.size() >= totalPelletsCollected) {
            beginSubPhaseC();
        }
    }

    /**
     * Commit 5d (spec §5.4): enter Sub-Phase C — the 10-second guilt
     * countdown. The Guilt counter becomes visible (spec §6.2) and climbs
     * quadratically from 0 (spec §15.1).
     */
    private void beginSubPhaseC() {
        state = GameState.SUB_PHASE_C;
        hud.objective = "You thought your guilt would save you."; // spec §5.4
        hud.showGuilt = true;
        hud.guilt = 0;
        subPhaseCStart = elapsed;
    }

    /**
     * Commit 5d (spec §5.4, §15.1): one Sub-Phase C tick. No safe square is
     * provided (spec §5.4); Pac-Man is frozen, guilt accelerates
     * ({@code 5·t²}), fear keeps rising at 10/s (spec §14.3). After 10 s the
     * ending reveal begins.
     */
    private void tickSubPhaseC(double dt) {
        double t = elapsed - subPhaseCStart;
        if (t > SUB_PHASE_C_DURATION) t = SUB_PHASE_C_DURATION;
        hud.guilt = (int) (GUILT_BASE_RATE * t * t);
        fearValue += FINAL_SEQ_FEAR_RATE * dt;
        if (fearValue < 0) fearValue = 0;
        hud.fear = (int) fearValue;
        if (t >= SUB_PHASE_C_DURATION) {
            beginEnding();
        }
    }

    /**
     * Commit 5d (spec §5.4): the ending reveal. Steps 1–5 over ~2.5 s:
     * white flash, the nine ghosts return as grey non-interactive sprites at
     * the Stage 2 spawn row (user-requested — death positions unused), guilt
     * shown prominently, fade to black, then WIN.
     */
    private void beginEnding() {
        state = GameState.ENDING;
        endingStart = elapsed;
        ghosts.spawnEndingGhosts(maze); // spec §5.4 step 2 (grey, row 1)
    }

    /**
     * Commit 5d (spec §5.4): ending reveal timing.
     * <pre>
     *   0.0–1.0 s  white flash (step 1)
     *   1.0–2.0 s  grey ghosts hold, guilt prominent (step 2)
     *   2.0–2.5 s  fade to black (step 4)
     *   2.5 s      WIN (step 5)
     * </pre>
     */
    private void tickEnding(double dt) {
        if (elapsed - endingStart >= 2.5) {
            state = GameState.WIN;
        }
    }

    /**
     * Commit 4c (spec §4.4): process one ghost kill in Stage 2.
     * <ol>
     *   <li>Record death position (spec §4.4.4, §5.4.2).</li>
     *   <li>Mark ghost permanently dead.</li>
     *   <li>If this is the first kill, activate all survivors
     *       ({@code moving=true}, spec §4.4.2 — Active Phase).</li>
     *   <li>Scale surviving ghosts' base speed
     *       ({@code base + increment × kills}, capped at
     *       {@code pacManBase − 0.1}, spec §13.2).</li>
     *   <li>Drop fear by {@code totalFearAtStageStart / 9}
     *       (spec §14.2 — all nine kills bring fear to exactly 0).</li>
     * </ol>
     */
    private void killGhost(Ghost g) {
        // 1. Record death position (ordered list, spec §4.4.4)
        deathPositions.add(new Point(g.tileCol(), g.tileRow()));

        // 2. Permanently remove
        g.setAlive(false);

        // 3. Increment kill count
        stage2Kills++;

        // 4. First kill → activate all survivors (Active Phase, spec §4.4.2)
        if (stage2Kills == 1) {
            for (Ghost survivor : ghosts.ghosts()) {
                if (survivor.alive()) survivor.setMoving(true);
            }
        }

        // 5. Speed scaling for all survivors (spec §13.2)
        double cap = pacMan.baseSpeedTiles() - 0.1;
        double newBase = Math.min(
                STAGE2_GHOST_BASE + STAGE2_SPEED_INCREMENT * stage2Kills, cap);
        for (Ghost survivor : ghosts.ghosts()) {
            if (survivor.alive()) survivor.setSpeedTiles(newBase);
        }

        // 6. Fear drop (spec §14.2): totalFear / 9 per kill, floored at 0
        fearValue -= totalFearAtStageStart / TOTAL_STAGE2_GHOSTS;
        if (fearValue < 0) fearValue = 0;
        hud.fear = (int) fearValue;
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
     * Commit 3j (spec §13.3, revised): derive Pac-Man's effective speed from
     * the distance to the nearest alive ghost:
     * <pre>
     *   pacSpeed = base × (PAC_FAR_FACTOR
     *                   + (PAC_NEAR_FACTOR − PAC_FAR_FACTOR) / (1 + d))
     * </pre>
     * Pac-Man is at {@code base × PAC_FAR_FACTOR} (0.5×) when a ghost is far
     * away and surges to {@code base × PAC_NEAR_FACTOR} (3×) when a ghost is
     * on top of him; he crosses his plain base speed at d = 4 tiles. When no
     * ghost is alive he runs at full base speed (kept for movement tests and
     * for a ghost-free maze). Ghosts get the mirror-image slowdown in
     * {@code GhostManager.updateAll} (spec §13.3). Re-applied each tick so the
     * speed tracks live positions; the base is never mutated, so Stage 2
     * kill-scaling (spec §13.2) still operates on a clean base.
     */
    private void applyProximitySpeeds() {
        double d = nearestGhostDist();
        // superSpeedBase() folds in the F-key 2× cheat (see PacMan).
        if (d < Double.MAX_VALUE) {
            pacMan.setEffectiveSpeed(pacMan.superSpeedBase()
                    * (PAC_FAR_FACTOR + (PAC_NEAR_FACTOR - PAC_FAR_FACTOR) / (1.0 + d)));
        } else {
            pacMan.setEffectiveSpeed(pacMan.superSpeedBase());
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
        if (pacMan.invulnerable()) return false; // I-key cheat: no death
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
                startStage2();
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

    /**
     * Commit 4a (spec §4.2): Stage 1 → Stage 2 handoff.
     * Pac-Man turns red, gets 1.5× Stage 1 base speed (4.5 tiles/s),
     * and resets to the lower-center spawn. Proximity modulation
     * (commit 3j) still applies on top of the new base each tick.
     */
    private void startStage2() {
        state = GameState.STAGE2;
        pacMan.setColor(Color.RED);
        pacMan.setSpeedTiles(4.5); // 1.5 × Stage 1 base (3.0), spec §4.2
        pacMan.setTile(PacMan.SPAWN_COL, PacMan.SPAWN_ROW);
        pacMan.setProgress(0.0);
        pacMan.setFacing(null);
        pacMan.setDesired(null);
        ghosts.spawnStage2Ghosts(maze); // commit 4b: 9 idle ghosts, 3 groups (spec §4.3)
        // Stage 2 ghosts flee Pac-Man (spec §4.4.2): override group behavior
        for (Ghost g : ghosts.ghosts()) {
            g.setFleeing(true);
        }
        // commit 4c: capture unbounded fear and clear kill state for the new run
        totalFearAtStageStart = fearValue; // spec §14.2
        deathPositions.clear();
        stage2Kills = 0;
        hud.showGuilt = false; // guilt only appears in Sub-Phase C (spec §6.2)
        hud.objective = "Make them pay."; // spec §4.1
    }

    /** R key from any state: full reset back to TITLE (spec §18). */
    public void handleRestart() {
        reset();
    }

    /**
     * CHEAT (F key, not in spec): toggle Pac-Man's 2× super speed.
     * <p>
     * The boost is stored on the entity as a multiplier over its base
     * ({@code PacMan.superSpeedBase()}). Stage 1/2 re-derive the effective
     * speed from that base every tick via {@link #applyProximitySpeeds()},
     * so the cheat survives proximity modulation; the ghost-free Final
     * Sequence ticks apply {@code superSpeedBase()} directly. A restart
     * clears the cheat (fresh {@code PacMan} starts with it off).
     */
    public void handleSuperSpeedToggle() {
        pacMan.setSuperSpeed(!pacMan.superSpeed());
        // Apply immediately so the very next movement tick is already boosted.
        pacMan.setEffectiveSpeed(pacMan.superSpeedBase());
    }

    /**
     * CHEAT (I key, not in spec): toggle Pac-Man invulnerability.
     * While active, ghost contact in Stage 1 and an unsafe Sub-Phase A
     * flash cannot kill Pac-Man (Stage 2 already cannot). Like the F-key
     * cheat, it lives on the entity and a restart clears it.
     */
    public void handleInvulnerabilityToggle() {
        pacMan.setInvulnerable(!pacMan.invulnerable());
    }

    /**
     * DEBUG WORKAROUND: N key — skip to the next state in the chain.
     * STAGE1 -> STAGE2 -> MONSTER_REVEAL -> SUB_PHASE_A -> SUB_PHASE_B
     * -> SUB_PHASE_C -> WIN. When skipping out of STAGE2, the remaining
     * alive ghosts' positions are recorded in deathPositions so the
     * ending reveal (Phase 5) has data to work with.
     * Not part of spec — intended for testing/rendering the final sequence
     * before its commits land.
     */
    public void handleSkipNext() {
        switch (state) {
            case STAGE1:
                startStage2();
                break;
            case STAGE2:
                for (Ghost g : ghosts.ghosts()) {
                    if (g.alive()) {
                        deathPositions.add(new Point(g.tileCol(), g.tileRow()));
                        g.setAlive(false);
                    }
                }
                beginMonsterReveal();
                break;
            case MONSTER_REVEAL:
                parkPacAtSpawn();
                beginSubPhaseA();
                break;
            case SUB_PHASE_A:
                beginSubPhaseB();
                break;
            case SUB_PHASE_B:
                beginSubPhaseC();
                break;
            case SUB_PHASE_C:
                beginEnding();
                break;
            case ENDING:
                state = GameState.WIN;
                break;
            default:
                break;
        }
    }

    public GameState state() {
        return state;
    }

    /**
     * Commit 4c (spec §4.4.4, §5.4.2): ordered list of tile positions where
     * Stage 2 ghosts were killed. Read by the ending reveal (Phase 5) to place
     * the grey non-interactive ghosts. Unmodifiable view.
     */
    public List<Point> deathPositions() {
        return Collections.unmodifiableList(deathPositions);
    }

    /** Number of Stage 2 ghosts killed in the current run (0–9). */
    public int stage2Kills() {
        return stage2Kills;
    }

    /**
     * Commit 4d (spec §3.6): Stage 1's pellet total, captured when Stage 2
     * ends. Sub-Phase B restores exactly this many pellets.
     */
    public int totalPelletsCollected() {
        return totalPelletsCollected;
    }

    /**
     * Commit 5c (spec §5.3): floor tiles already carrying a restored pellet.
     * Exposed for rendering (the pellet overlay) and for tests. Unmodifiable.
     */
    public Set<Point> restoredPellets() {
        return Collections.unmodifiableSet(restoredPellets);
    }

    /** Elapsed time at which the monster-reveal wait began (commit 4d). */
    public double monsterRevealStart() {
        return monsterRevealStart;
    }

    /**
     * Commit 5d (spec §5.4): elapsed time at which the ending reveal began.
     * Read by rendering to time the flash / fade beats.
     */
    public double endingStart() {
        return endingStart;
    }

    /**
     * Commit 5b (spec §5.2): the Sub-Phase A state machine, exposed for
     * rendering (safe-square tile, flash state/timer) and for tests.
     */
    public FinalSequence finalSeq() {
        return finalSeq;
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
