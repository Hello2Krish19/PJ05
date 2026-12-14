# Zoo.md — Phase 3 complete (commits 1a–3j done)

## What exists

| File | Role |
|------|------|
| `src/Main.java` | EDT entry point; `new GameFrame().setVisible(true)` |
| `src/ui/GameFrame.java` | 800×700, non-resizable, `#0a0a1a`, EXIT_ON_CLOSE; adds `GamePanel` |
| `src/ui/GamePanel.java` | All UI: timer, key listener, paint switch; maze origin constants |
| `src/ui/FontLoader.java` | `title()` 32pt / `hud()` 16pt / `objective()` 12pt, all bold; resolves PressStart2P TTF (resource or `.`/`..`/`fonts/` file), else MONOSPACED fallback |
| `src/ui/SpriteRenderer.java` | Stateless drawing: `drawMaze(g2, maze, ox, oy)`, `drawPellets(g2, maze, ox, oy)`, `drawHud(g2, hud)`, `drawObjective(g2, text, mazeRightX, belowMazeY)`, `drawPacMan(g2, cx, cy, size, color, animFrame, facing)`, `drawGhosts(g2, ghosts, ox, oy, elapsed)` |
| `src/game/pacman/PacMan.java` | Pac-Man entity (commit 3a): `tileCol/tileRow`, `progress` (sub-tile 0–1), `facing`, `desired`, `speedTiles=3.0`, `baseSpeedTiles` (commit 3j), `animFrame`, `color`; `setSpeedTiles` re-tunes the base, `setEffectiveSpeed` is the per-tick proximity-modulated value (commit 3j); `pixelX(ox)`/`pixelY(oy)` for rendering |
| `src/game/ghosts/Ghost.java` | Ghost entity (commit 3d): `id`, `tileCol/tileRow`, `progress`, `facing`, `speedTiles=2.5`, `baseSpeedTiles` (commit 3j), `color`, `small`, `alive`, `moving`, `Behavior behavior` (enum `HUNTER/AMBUSHER/PATROLLER`); `setSpeedTiles` re-tunes the base (Stage 2 kill-scaling), `setEffectiveSpeed` is the per-tick proximity-modulated value (commit 3j); `pixelX(ox)`/`pixelY(oy)` |
| `src/game/ghosts/GhostManager.java` | Ghost list: `AMBUSHER_LOOKAHEAD = 3` (commit 3g), `spawnStage1Ghosts()` (3 ghosts at (5,1)/(8,1)/(11,1)), `spawn(id,col,row,color,behavior,speed)` (commit 3f), `clear()`, `ghosts()`, `isAnyAlive()`, `aliveCount()`, `indexOfBehavior(b)` (commit 3f), `updateAll(dt, maze, pacCol, pacRow, pacFacing)` — HUNTER AI (commit 3f), AMBUSHER AI (commit 3g), PATROLLER AI (commit 3h); 7-arg overload `updateAll(..., pacPx, pacPy)` applies proximity slowdown each tick (commit 3j). `SLOW_FLOOR = 0.3` and public static `proximitySpeed(base, pacPx, pacPy, g)` (commit 3j, spec §13.3). `predictPacManTile(maze, pac, pacFacing)` public static helper (commit 3g). No ghost–ghost collision (spec §3.2). |
| `src/game/GameState.java` | 9-value enum |
| `src/game/Direction.java` | `UP/DOWN/LEFT/RIGHT` |
| `src/game/Point.java` | Immutable `(col, row)` tile coordinate; proper `equals`/`hashCode`/`toString` |
| `src/game/Maze.java` | Tile-grid model; `WALL=0`/`FLOOR=1`/`TILE=26` constants; Stage 1 layout (17×13, 99 floor tiles); pellet overlay `boolean[][]` (one per floor tile); accessors `cols()`, `rows()`, `isWall`, `isFloor`, `inBounds`, `tile`, `floorTiles()`, `floorCount()`, `canMove`, `randomFloorTile(Random)`, `pathNextStep(from, to)` (commit 3e BFS), `pixelWidth()`, `pixelHeight()`, `hasPellet(c,r)`, `totalPelletCount()`, `pelletCount()`, `removePellet(c,r)`, `reset()` (restores pellets) |
| `src/game/HudModel.java` | Pure data: `int pellets`, `int fear`, `int guilt`, `String objective`, `boolean showGuilt`; `reset()` zeroes all fields |
| `src/game/GameLogic.java` | Pure (no Swing): `state`, `elapsed`, `lastDirection`, `maze`, `hud`, `pacMan`, `ghosts`, `fearValue` (commit 3i, unbounded above per commit 3j), `PAC_BOOST = 1.0` (commit 3j); `tick(dt)` (STAGE1 → `tickStage1`: `applyProximitySpeeds` + `tickPacMan` + 7-arg `ghosts.updateAll` + `tickFear` + `checkGhostCollision`→DEATH + `tickPellets`), `applyProximitySpeeds()` / `nearestGhostDist()` (commit 3j, spec §13.3), `handleStart()`, `handleDirection(d)`, `handleRestart()`, `maze()`, `hud()`, `pacMan()`, `ghosts()`, `setState(s)` |
| `src/tests/PacManMoveTest.java` | Headless movement verification (commit 3a): 13 tests for spawn, move, wall-block, reversal, cornering |
| `src/tests/VerticalMoveTest.java` | Regression test for vertical cornering fix: 8 tests (W/S from spawn blocked, approach col 7/11 + buffer UP, reverse DOWN, corridor travel) |
| `src/tests/PelletTest.java` | Headless pellet verification (commit 3c): 25 tests for placement, collection, counter, STAGE1→STAGE2 transition, maze reset, full restart. `testPelletCounter`/`testRestartResetsPellets` clear ghosts after start (commit 3j) — the proximity boost would break the exact 1-tile-per-`tick(1/3 s)` timing |
| `src/tests/GhostTest.java` | Headless ghost verification (commit 3d): 27 tests for spawn count/positions/behaviors/colors/speed, alive state, pixel position, restart reset |
| `src/tests/PathTest.java` | Headless BFS verification (commit 3e): 23 tests for degenerate cases, straight corridors, wall detours, optimal convergence vs independent BFS reference, unreachable tiles, adjacent-floor invariant |
| `src/tests/HunterTest.java` | Headless Hunter AI verification (commit 3f): 21 tests for first-step legality, optimal convergence vs BFS on 7 spawn/target pairs, dead-end recovery, tracking a moving Pac-Man, hold-on-target, non-Hunter isolation, wall-spawn rejection. Updated in 3g to expect the Ambusher to move; updated again in 3h to expect the Patroller to move (all three ghosts now active). |
| `src/tests/AmbusherTest.java` | Headless Ambusher AI verification (commit 3g): 30 tests for prediction projection (full + clamped at walls, never on a wall tile), stopped-Pac-Man fallback, first-step legality, prediction-not-current discriminating case, optimal convergence vs BFS on 6 spawn/pac pairs, tracking a moving Pac-Man to its final predicted tile, hold-on-prediction, three-ghosts-active isolation (updated in 3h to expect the Patroller to move) |
| `src/tests/PatrollerTest.java` | Headless Patroller AI verification (commit 3h): 13 tests for spawn-start, first-step legality (lateral at walled row 1), no-reversal-when-alternatives-exist (deterministic forced case at (8,11)), reversal-in-dead-end (forced case at (1,1)), long-run wander stays on floor, all-three-ghosts-move isolation |
| `src/tests/Stage1Test.java` | Headless Stage 1 verification (commit 3i, extended by 3j): 34 checks for spawn separation, objective text, fear zero-with-no-ghosts, fear increase with ghosts present, fear unbounded (>100 after 25 s), collision death (same tile), no-collision (tiles apart), restart resets fear/state, death freezes fear+state, proximity speed formula (pure math), proximity speed in-game (one tick) |

## Key implementation decisions (read before continuing)

**Game loop lives in `GamePanel`, started in its constructor, never stopped.**
`Timer(16ms)` with `setCoalesce(true)`. Each callback: compute `dt` from `System.nanoTime()` deltas (real elapsed seconds, not assumed 1/60), call `gameLogic.tick(dt)`, `repaint()`. Already running since 1d. **No need to start a timer in any later commit.**

**Focus model:** panel is `setFocusable(true)`; focus requested on EDT at construction and again after every keypress (`requestFocusInWindow()`).

**Key handling in `GamePanel.handleKey`:** `VK_R` → always `handleRestart()`. On `TITLE`, any other key → `handleStart()`. Otherwise arrow/WASD → `toDirection()` → `handleDirection()`. `toDirection(int)` already maps all 8 keys.

**`paintComponent` is a `switch (gameLogic.state())`:** `TITLE` → `drawTitle`, `STAGE1` → `drawMaze` + `drawPellets` + `drawGhosts` + `drawHud` + `drawObjective` + `drawPacMan`, `DEATH` → `drawDeath`, `WIN` → `drawWin`, default → "State: <name>" placeholder. New states get their own `case` as content is added.

**Maze origin (commit 2b):** `MAZE_ORIGIN_X = 179` (horizontally centered), `MAZE_ORIGIN_Y = 292` (lower half, 70px band below for objective line, upper third clear for monster). Computed as class constants in `GamePanel` from the fixed `17×Maze.TILE` / `13×Maze.TILE` dimensions.

**HUD placement (commit 2c, spec §7.3):**
- Statistics corner: upper-left, `HudModel` values drawn via `SpriteRenderer.drawHud(g2, hud)` starting at pixel `(12, 14)`, one line per counter (`Pellets: n`, `Fear: n`, `Guilt: n` when `showGuilt` is true, in red).
- Objective line: right-aligned beneath the maze, drawn via `SpriteRenderer.drawObjective(g2, text, mazeRightX, belowMazeY)`. `mazeRightX = MAZE_ORIGIN_X + MAZE_PX_W`, `belowMazeY = MAZE_ORIGIN_Y + MAZE_PX_H`; text sits at `belowMazeY + 20`.
- On `handleStart()`, `hud.objective` is set to `"Collect all pellets"` (placeholder — will be set properly in commit 3i alongside full Stage 1 setup).

**Pac-Man entity (commit 3a, replaces debug placeholder from 2d):**
- `src/game/pacman/PacMan.java`: `tileCol/tileRow` (current tile anchor), `progress` (0.0–1.0 sub-tile fraction along `facing`), `facing` (null = stopped), `desired` (buffered player input), `speedTiles = 3.0` (spec §13.1), `animFrame`, `color = YELLOW`.
- `pixelX(originX)` / `pixelY(originY)` compute the pixel center by offsetting the tile center by `progress * TILE` in the facing direction.
- Movement in `GameLogic.tickPacMan(dt)`:
  1. **Reversal**: if `desired` is opposite `facing`, remap the tile anchor to the tile being approached, flip progress to `1.0 - progress`, set `facing = desired`. Position is continuous (no teleport).
  2. **Cornering**: at tile center (`progress < 0.1`), if `desired` is set and open, switch `facing` to `desired`.
  3. **Start**: if `facing == null` and `desired` is open, begin moving.
  4. **Advance**: `newProgress = progress + speed * dt`. While `newProgress >= 1.0`, snap to next tile. If next tile is wall, stop at tile center (`progress = 0`, `facing = null`).
  5. **In-loop cornering (bug fix):** When the while-loop snaps Pac-Man to a new tile center, it immediately checks if `desired` is a valid perpendicular direction from that tile and switches `facing` if so. This fixes the issue where W/S were unresponsive at intersections because the top-of-tick cornering check (using `isAtTileCenter()` with a tight tolerance) could miss the tile boundary due to variable `dt`.
- **Cornering tolerance:** `isAtTileCenter()` uses `progress < 0.1` (not 0.001) to accommodate variable frame delta-time.
- `handleDirection(dir)`: sets `lastDirection` and `pacMan.desired`. If Pac-Man is stopped and the direction is open, immediately sets `facing`.
- `SpriteRenderer.drawPacMan(g2, cx, cy, size, color, animFrame, facing)` (commit 3b): pie-wedge mouth that oscillates over 4 frames. `animFrame` 0 = wide open (50°), 1 = 30°, 2 = 10°, 3 = closed (solid circle). Mouth direction follows `facing`; when `facing` is `null` the mouth faces right (idle).
- Verified: 13/13 headless tests pass (`tests/PacManMoveTest.java`) — spawn, move, wall-block, reversal, cornering, stop-at-wall.
- Verified: 8/8 vertical movement tests pass (`tests/VerticalMoveTest.java`) — W/S blocked at spawn, cornering at cols 7/11, DOWN reversal, corridor travel.

**`GameLogic.maze` and `GameLogic.hud` are both created in `reset()`** — a fresh instance per run. The `Maze` tile grid is immutable after construction; `Maze.reset()` restores the pellet overlay (commit 3c). `HudModel.reset()` zeroes all fields including `showGuilt`.

**`GameLogic.elapsed` only resets on `reset()` (R key / init) — not on TITLE→STAGE1.** So `elapsed` at STAGE1 start = time spent on title. If later commits use `elapsed` for gameplay timers, use a per-phase timer (the plan's `dt`-accumulated fields) rather than `elapsed` directly. `elapsed` is fine for pure animation (blinking) since it's periodic.

**Win screen currently hardcodes "Guilt: 500"** — replace with the real `gameLogic.hud().guilt` value in Phase 5.

**Pellet collection (commit 3c):**
- `Maze` holds a `boolean[][] pellet` overlay, initialized to `true` on every floor tile at construction.
- `Maze.totalPelletCount()` = 99 for Stage 1; `Maze.pelletCount()` = remaining (decrements on collection).
- `Maze.removePellet(c, r)` clears the flag and decrements the remaining count.
- `Maze.reset()` restores all floor tiles to `pellet=true` and `remainingPellets = totalPellets`.
- `GameLogic.tickPellets()` runs **after** `tickPacMan(dt)` each STAGE1 tick: if Pac-Man is at a tile center (`progress < 0.1`) and the tile has a pellet, it's collected (`hud.pellets++`, `maze.removePellet`). If `maze.pelletCount() == 0` after collection, `state` transitions to `STAGE2` (stub; real handoff in Phase 4).
- `SpriteRenderer.drawPellets(g, maze, ox, oy)` draws each remaining pellet as a 6px-diameter warm-white circle (`#ffffcc`) centered on its tile. Called from `GamePanel.paintComponent` in the STAGE1 case, between `drawMaze` and `drawHud`.
- Verified: 25/25 headless tests pass (`tests/PelletTest.java`) — placement, collection, counter, transition, reset, restart.

**Ghost entities (commit 3d):**
- `src/game/ghosts/Ghost.java`: same tile-grid movement model as `PacMan` (`tileCol/tileRow`, `progress`, `facing`, `speedTiles=2.5`), plus `id`, `color`, `small`, `alive`, `moving`, `Behavior` enum. Ghosts are **static placeholders** in commit 3d — `updateAll` is a no-op for movement; AI arrives in 3f–3h.
- `src/game/ghosts/GhostManager.java`: owns the `List<Ghost>`, `spawnStage1Ghosts()` places 1 Hunter (red, (5,1)), 1 Ambusher (pink, (8,1)), 1 Patroller (cyan, (11,1)) — upper-center row 1, 3 tiles apart (spec §12.1). No ghost–ghost collision is ever tested (spec §3.2 / §18).
- `SpriteRenderer.drawGhosts(g, ghosts, ox, oy, elapsed)`: each alive ghost drawn as a dome body + 3-bump wavy skirt + white eyes with black pupils; bobbing via `phase = (int)(elapsed*6 + ghost.id()) % 2` (2px offset on odd frames, spec §7.4). Small ghosts render at `tile-10` px, normal at `tile-4`.
- `GameLogic`: `ghosts` field created in `reset()` via `new GhostManager()` + `spawnStage1Ghosts()`; `tick` calls `ghosts.updateAll(...)` for STAGE1; `ghosts()` accessor for rendering.
- Verified: 27/27 headless tests pass (`tests/GhostTest.java`) — spawn count/positions/behaviors/colors/speed, alive state, pixel position, restart reset.

**BFS pathfinding (commit 3e):**
- `Maze.pathNextStep(Point from, Point to)`: BFS over floor tiles (4-neighbors, `ArrayDeque`, visited + parent arrays), stops expanding as soon as `to` is visited; walks the parent chain back from `to` until it reaches `from`, returning that first step.
- Contract: returns `null` when either point is a wall/out-of-bounds, when `from == to` (no step needed — caller should stop), or when `to` is unreachable (sealed region). Otherwise returns a floor tile that is exactly 1 Manhattan step from `from`.
- **Greedy-step convergence property:** repeatedly calling `pathNextStep(cur, target)` from a ghost at tile centers reaches the target in exactly the BFS-optimal number of steps (verified for 6 start tiles against an independent reference BFS). This is what makes commits 3f/3g trivial: ghost just steps onto the returned tile each time it reaches a center.
- No caching/memoization — maze is 17×13, BFS is microseconds; ghosts recompute per tile center (spec §3.3 note).
- Verified: 23/23 headless tests pass (`tests/PathTest.java`).

**Hunter AI (commit 3f):**
- `GhostManager.updateAll` dispatches HUNTER ghosts to `tickHunter(g, dt, maze, pac)`.
- `tickHunter`: at every tile center (`progress < 0.1`), re-plans via `maze.pathNextStep(curTile, pacTile)` and sets `facing` to the heading of that first step. Sub-tile motion mirrors `GameLogic.tickPacMan` (advance `speed*dt`, snap across tile centers, stop at walls).
- **Design note:** the first implementation used a Manhattan-greedy "continue straight only if strictly closer" rule, which wandered into the (1,1) dead-end pocket and took 18 tiles instead of the optimal 14 for (5,1)→(1,11). Re-planning at *every* tile center is simpler, matches spec §3.3 exactly ("Path is computed over passable tiles (e.g., BFS / shortest-path), and the ghost takes one step toward Pac-Man each move"), and is cheap (BFS on 17×13 ≈ microseconds; at most one re-plan per 0.4s per ghost at 2.5 tiles/s).
- `GhostManager.spawn(...)` added for AI tests and future Stage 2 group placement; rejects wall tiles with `IllegalArgumentException` (validated against `mazeRef`, bound on each `updateAll` call).
- Verified: 21/21 headless tests pass (`tests/HunterTest.java`) — first-step legality, optimal convergence on 7 spawn/target pairs (including the dead-end-pair), dead-end recovery from a wall-facing heading, catching a slower moving Pac-Man, hold-on-target with no drift, non-Hunter isolation.

**Ambusher AI (commit 3g):**
- `GhostManager.updateAll` dispatches AMBUSHER ghosts to `tickAmbusher(g, dt, maze, pac, pacFacing)`; PATROLLER remains a static placeholder (commit 3h).
- `predictPacManTile(maze, pac, pacFacing)` (public static): projects Pac-Man's current tile `AMBUSHER_LOOKAHEAD = 3` steps along `pacFacing`, stopping early at the first wall (clamped, spec §3.3). Prediction is always a floor tile. `pacFacing == null` (stopped Pac-Man) → prediction is Pac-Man's own tile (no information to project from).
- `tickAmbusher`: structurally identical to `tickHunter` — at every tile center, re-plans via `maze.pathNextStep(curTile, predictedTile)` and sets `facing` to the heading of that first step; sub-tile advance loop is the same. The only difference from the Hunter is the target: predicted tile instead of current tile. This inherits the Hunter's optimal-convergence and dead-end-immunity properties for free.
- **Discriminating behavior verified:** with Pac-Man at (4,11) facing RIGHT (predicted (7,11)), an Ambusher at (5,1) steps RIGHT (toward the prediction, via the col-7 corridor) — a Hunter in the same situation would step LEFT (toward the current tile, via the col-3 corridor).
- Verified: 30/30 headless tests pass (`tests/AmbusherTest.java`) — prediction projection (4 directions), wall clamping (border walls, mid-corridor stops), stopped-Pac-Man fallback, first-step legality, prediction-not-current, optimal convergence on 6 spawn/pac pairs vs independent BFS, tracking a moving Pac-Man to its final predicted tile, hold-on-prediction with no drift, three-ghosts-active isolation.

**Patroller AI (commit 3h):**
- `GhostManager.updateAll` dispatches PATROLLER ghosts to `tickPatroller(g, dt, maze)`. All three Stage 1 ghosts now move.
- `tickPatroller`: at each tile-center crossing the ghost gathers the non-wall neighbor directions, excludes the reversal of its *arrival* direction when 2+ alternatives exist (spec §3.3 "reversal-when-alternatives-exist"), and picks one uniformly at random via a `Random` field (`rng`).
- **One pick per crossing (design decision):** unlike the deterministic Hunter/Ambusher — which re-plan toward a fixed target at the top of the tick while `progress < 0.1` (idempotent, safe to repeat) — a random re-roll inside that window would let the patroller "second-guess" its heading 1–2 times per tile. So the Patroller re-picks *inside* the advance loop the moment it crosses onto a new tile, passing the just-traveled direction as `arrival` to `pickPatrolDirection(g, maze, arrival)`. A freshly spawned / stopped ghost (`facing == null`) picks once at the top of the tick. This yields exactly one random choice per tile-center crossing.
- **Every picked direction is guaranteed floor** (`pickPatrolDirection` only returns directions where `maze.canMove` is true), so the advance loop never runs into a wall — no separate wall check needed.
- In a dead end (only 1 valid direction) the ghost takes it even if it is a reversal — no alternative exists.
- Verified: 13/13 headless tests pass (`tests/PatrollerTest.java`) — spawn-start, first-step legality (lateral at walled row 1), no-reversal-when-alternatives-exist (deterministic forced case at (8,11) → continues LEFT), reversal-in-dead-end (forced case at (1,1) → RIGHT), long-run wander stays on floor, all-three-ghosts-move isolation.

**Stage 1 spawn, fear proximity, death (commit 3i):**
- `GameLogic.tickStage1(dt)` (new, called for STAGE1) reorders the tick per spec §11.4: `tickPacMan` → `ghosts.updateAll` → `tickFear` → `checkGhostCollision` → `tickPellets`. On collision, state = DEATH and the tick returns early (pellets not checked that frame).
- **Fear (spec §14.1):** `proximity = 1/(1 + distToNearestAliveGhost)` where dist is Euclidean in *tile units* (pixel-center distance ÷ `Maze.TILE`); `fearValue += proximity * BASE_FEAR_RATE * dt` with `BASE_FEAR_RATE = 15.0`. A ghost on top (dist 0, proximity 1) fills the bar in ~1.5 s; ~2 tiles out (proximity 1/3) takes ~20 s. `fearValue` is a `double` accumulator (fractional carry) so small per-frame increments aren't lost to int truncation; `hud.fear` = clamped int 0–100 (commit 3j removed the 100 cap — see below). Reset to 0 in `GameLogic.reset()`.
- **Death (spec §3.4):** AABB overlap between Pac-Man's and each alive ghost's bounding boxes. Box sizes match the rendered sprites: Pac-Man and normal ghosts `TILE - 4` = 22 px, small ghosts `TILE - 10` = 16 px. Entities one full tile apart (26 px center-to-center) do NOT collide (26 > 22 = combined half-widths); co-located ones do. `pixelX(0)`/`pixelY(0)` used (translation-invariant, origin cancels in the difference).
- **Spawn + objective** were already in place from 3c/3d: Pac-Man (8,11), ghosts (5,1)/(8,1)/(11,1) at 2.5 tiles/s, `hud.objective = "Collect all pellets"` on `handleStart()`.
- **Test isolation:** `PacManMoveTest.newStage1()` and each `VerticalMoveTest` block now call `logic.ghosts().clear()` after `handleStart()` — with live ghosts, the Hunter/Ambusher converge on stationary Pac-Man in ~2.8–4.5 s and would turn long movement runs into DEATH (the new, correct behavior). Movement tests stay deterministic; Stage 1 behavior with ghosts is covered by `Stage1Test`.
- **Pinning gotcha (Stage1Test):** a ghost at/near a tile center re-picks its heading the next tick, so `setFacing(null)` only holds ~1–2 ticks (bounded creep ≤ ~0.1–0.2 tiles). Pinned-ghost tests place the ghost ≥2 tiles away so the creep can never reach the 22 px overlap threshold.
- Verified: 22/22 headless tests pass (`tests/Stage1Test.java`) — spawn separation, objective, fear zero/no-ghosts, fear increase, fear clamp 100, same-tile death, no-collision-when-apart, restart clears fear+state, death freezes fear+state.
- **All 182 headless tests pass** (22 Stage1 + 13 Patroller + 30 Ambusher + 21 Hunter + 27 Ghost + 25 Pellet + 23 Path + 13 PacManMove + 8 VerticalMove).

**Proximity speed modulation + unbounded fear (commit 3j):**
- **Speed model (spec §13.3, new):** per tick, `d` = Euclidean distance in tile units (pixel-center distance ÷ `Maze.TILE`, origin-0 pixels — translation-invariant). Pac-Man: `pacSpeed = pacBase × (1 + PAC_BOOST/(1+d))` with `PAC_BOOST = 1.0` → up to 2× base at d=0, base at large d. Each ghost: `ghostSpd = ghostBase × (SLOW_FLOOR + (1−SLOW_FLOOR)·d/(1+d))` with `SLOW_FLOOR = 0.3` → 30% of base at d=0, asymptotes to base. Both share the `1/(1+d)` proximity shape from the fear model.
- **Base vs effective speed (key design decision):** `PacMan` and `Ghost` each gained a `baseSpeedTiles` field. `setSpeedTiles(s)` (existing API, used by Stage 2 kill-scaling per spec §13.2) sets **both** base and effective; new `setEffectiveSpeed(s)` sets only the effective value that the advance loops consume (`speedTiles() * dt`). `GameLogic.applyProximitySpeeds()` re-derives both effective speeds from live positions **every tick**, so modulation can never corrupt the base.
- **Where it runs:** `GameLogic.tickStage1` calls `applyProximitySpeeds()` first, then passes Pac-Man's pixel position to the new 7-arg `GhostManager.updateAll(dt, maze, pacCol, pacRow, pacFacing, pacPx, pacPy)`, which sets each ghost's effective speed before dispatching its AI. A 5-arg compat overload (base speed only) keeps the AI unit tests (Hunter/Ambusher/Patroller) compiling unchanged — they assert tile counts, not timing.
- **Unbounded fear (spec §14.1/§14.2):** the `if (fearValue > 100) fearValue = 100;` clamp in `tickFear` is removed (floor at 0 kept). Rationale (user-directed): Stage 2 has 9 ghosts (3 groups of 3) and fear should drop by `totalFear/9` per kill where `totalFear` = the unbounded fear carried into Stage 2, so all nine kills bring fear to exactly 0.
- **Test isolation:** `PelletTest.testPelletCounter` and `testRestartResetsPellets` call `logic.ghosts().clear()` after `handleStart()` — with a ghost 2 tiles away the proximity boost makes Pac-Man 4.0 tiles/s, so `tick(1.0/3.0)` would cross >1 tile and break the exact-1-tile pellet-window assertions. Same isolation convention as commit 3i for PacManMoveTest/VerticalMoveTest.
- **AI tests unaffected:** `runToTarget` counts tile crossings (speed-independent) and MAX_TICKS=5000 (≈83 s at dt=1/60) dwarfs the extra final-approach time from the slowdown; hold-on-target tests never move.
- `Stage1Test`: `testFearClampsAt100` → `testFearUnbounded` (pin a patroller 2 tiles away for 25 s → fear ≈125 > 100, state still STAGE1); new `testProximitySpeedFormula` (pure `GhostManager.proximitySpeed` math: d=0 → 0.75, d=5 → 53/24, monotone, ≤ base); new `testProximitySpeedInGame` (one tick at d=2: pac 4.0, ghost 23/12, both bases untouched).
- **All 194 headless tests pass** (34 Stage1 + 13 Patroller + 30 Ambusher + 21 Hunter + 27 Ghost + 25 Pellet + 23 Path + 13 PacManMove + 8 VerticalMove).

**`FontLoader` variants derive from a cached static base on each call** (not themselves cached); `registerFont` only for loaded TTFs, never the fallback.

**`SpriteRenderer` is stateless** — all methods take their data as parameters. No fields beyond constants. This makes it trivially reusable across phases and testable in isolation.

## Stage 1 maze layout (commit 2a)

```
#################   row 0:  top border
#...............#   row 1:  open corridor — ghost spawn zone (8,1)
###.###.###.###.#   row 2:  wall blocks, gaps at cols 3,7,11,15
###.###.###.###.#   row 3:  wall blocks (same as row 2)
#...............#   row 4:  open corridor
###.###.###.###.#   row 5:  wall blocks (same as row 2)
#...............#   row 6:  open corridor
###.###.###.###.#   row 7:  wall blocks (same as row 2)
###.###.###.###.#   row 8:  wall blocks (same as row 2)
#...............#   row 9:  open corridor
###.###.###.###.#   row 10: wall blocks (same as row 2)
#...............#   row 11: open corridor — Pac-Man spawn zone (8,11)
#################   row 12: bottom border
```

- 17 cols × 13 rows, 99 floor tiles, fully enclosed, left-right symmetric
- All 99 floor tiles verified reachable via BFS from spawn
- Pixel size: 442×338
- **Vertical corridors exist only at cols 3, 7, 11, 15** — any other column is walled between rows 1–11

## Conventions to keep

- Packages: `ui.*` for Swing, `game.*` for pure logic. No Swing imports in `game/` **except `java.awt.Color` for entity render colors** (PacMan/Ghost colors are data, not UI logic — consistent since commit 3a).
- Compile check: `javac Main.java ui/*.java game/*.java game/pacman/*.java game/ghosts/*.java` from `src/` (tests excluded — they need the JUnit jar).
- `TILE = 26`, grid `17×13` — defined in `Maze.TILE` (static constant). `GamePanel` derives pixel dimensions from it.
- **Stale bytecode:** if behavior doesn't match edits, `find . -name "*.class" -delete` before recompiling.

## Done

### Commit 3h — Patroller AI ✅
- `GhostManager`: `updateAll` dispatches PATROLLER to `tickPatroller`; `rng` field for random wander; `pickPatrolDirection(g, maze, arrival)` helper; `reversalOf(d)` helper.
- `tickPatroller`: random wander — one direction choice per tile-center crossing, reversal excluded when alternatives exist (spec §3.3); re-picks inside the advance loop (see decision notes above).
- `src/tests/PatrollerTest.java`: 13 headless checks — spawn-start, first-step legality, no-reversal-when-alternatives (forced), reversal-in-dead-end (forced), long-run wander on floor, all-three-ghosts-move.
- `tests/HunterTest.testNonHuntersUnaffected` and `tests/AmbusherTest.testNonAmbushersUnaffected` updated: Patroller now expected to move (all three ghosts active).
- All 160 headless tests pass (13 Patroller + 30 Ambusher + 21 Hunter + 27 Ghost + 25 Pellet + 23 Path + 13 PacManMove + 8 VerticalMove).

### Commit 3g — Ambusher AI ✅
- `GhostManager`: `AMBUSHER_LOOKAHEAD = 3` constant; `updateAll` dispatches AMBUSHER to `tickAmbusher`; public static `predictPacManTile(maze, pac, pacFacing)` — projects 3 tiles along Pac-Man's facing, clamped at walls, null-facing → current tile.
- `tickAmbusher`: re-plans via `pathNextStep` toward the predicted tile at every tile center; same sub-tile advance loop as the Hunter (commit 3f).
- `src/tests/AmbusherTest.java`: 30 headless checks — prediction projection/clamping, stopped-Pac-Man fallback, first-step legality, prediction-not-current discriminating case, optimal convergence on 6 pairs, moving-Pac-Man tracking, hold-on-prediction, Patroller isolation.
- `tests/HunterTest.testNonHuntersUnaffected` updated: Ambusher now expected to move (only Patroller static until 3h).
- All 147 headless tests pass (30 Ambusher + 21 Hunter + 27 Ghost + 25 Pellet + 23 Path + 13 PacManMove + 8 VerticalMove).

### Commit 3f — Hunter AI ✅
- `GhostManager`: `updateAll` dispatches HUNTER to `tickHunter` (re-plan via `pathNextStep` at every tile center, then advance sub-tile like Pac-Man); `spawn(id,col,row,color,behavior,speed)` helper (wall-rejecting); `indexOfBehavior(b)` accessor.
- `src/tests/HunterTest.java`: 21 headless checks — first-step legality (walled-below spawn goes lateral), optimal convergence vs BFS on 7 pairs, dead-end recovery, moving-Pac-Man tracking, hold-on-target, non-Hunter isolation, wall-spawn rejection.
- All 96 prior headless tests still pass (13+8+25+27+23).

### Commit 3e — BFS pathfinding helper ✅
- `src/game/Maze.java`: added `pathNextStep(Point from, Point to)` — BFS over floor tiles (4-neighbors), returns first step of a shortest path; `null` for wall/out-of-bounds/same-tile/unreachable.
- `src/tests/PathTest.java`: 23 headless checks — degenerate args, adjacent + straight-corridor first steps, wall-detour correctness (col-7 route over col-3 route), optimal-convergence vs an independent reference BFS for 6 start tiles, sealed-tile unreachable both directions, adjacent-floor invariant across all 98 reachable tiles.
- All 73 prior headless tests still pass (13 PacManMove + 8 VerticalMove + 25 Pellet + 27 Ghost).

### Commit 3d — Ghost entity + rendering + bobbing ✅
- `src/game/ghosts/Ghost.java`: tile-grid entity with `id`, `Behavior` enum (`HUNTER`/`AMBUSHER`/`PATROLLER`), `small`/`alive`/`moving` flags, `speedTiles=2.5`; same `pixelX`/`pixelY` model as PacMan.
- `src/game/ghosts/GhostManager.java`: `spawnStage1Ghosts()` (red (5,1), pink (8,1), cyan (11,1)), `updateAll` stub, `isAnyAlive`, `aliveCount`. No ghost–ghost collision (spec §3.2).
- `SpriteRenderer.drawGhosts`: dome + 3-bump skirt + eyes; bobbing at 6 fps offset per ghost id (spec §7.4).
- `GameLogic`: `ghosts` field + `ghosts()` accessor; `tick` calls `ghosts.updateAll` in STAGE1.
- `GamePanel`: `drawGhosts` called in STAGE1 case after `drawPellets`, before `drawHud`.
- Verified: 27/27 headless tests pass (`tests/GhostTest.java`).

### Commit 3c — Pellets: placement, collection, counter ✅
- `Maze`: added `boolean[][] pellet` overlay (one per floor tile), `totalPelletCount()`, `pelletCount()`, `hasPellet(c,r)`, `removePellet(c,r)`; `reset()` now restores all pellets.
- `GameLogic.tickPellets()`: after `tickPacMan`, checks if Pac-Man is at a tile center on a pellet tile → collects it, `hud.pellets++`; if `pelletCount() == 0` → `state = STAGE2` (stub).
- `SpriteRenderer.drawPellets(g, maze, ox, oy)`: 6px warm-white dots centered on each remaining pellet tile.
- `GamePanel`: `drawPellets` called in STAGE1 case between `drawMaze` and `drawHud`.
- Verified: 25/25 headless tests pass (`tests/PelletTest.java`).

### Commit 3b — Pac-Man mouth animation ✅
- `SpriteRenderer.drawPacMan` now takes `animFrame` (0–3) and `facing` (nullable `Direction`).
- Mouth open-angle: `{50°, 30°, 10°, 0°}` per frame; `0°` draws a solid circle (fully closed).
- `facing` null → mouth faces right (idle). Otherwise mouth points in the `facing` direction.
- `GamePanel` passes `pm.animFrame()` and `pm.facing()` to the renderer.
- `animFrame` is already computed in `GameLogic.tickPacMan`: `(int)(elapsed * 8) % 4` — 8 fps cycle.
- All 13 existing headless tests still pass.


## Next up: Phase 4 — Stage 2 (commit 4a)

### Commit 4a — Stage 2 entry: red + faster Pac-Man
- `startStage2()`: on STAGE1 completion, Pac-Man `color = RED`, `speedTiles = 4.5`, reset Pac-Man to lower-center spawn.
- Objective text → "Make them pay."
- **Verify**: entering STAGE2 turns Pac-Man red and noticeably faster.

## Done (Phase 3)

### Commit 3j — Proximity speed modulation + unbounded fear ✅
- `PacMan`/`Ghost`: `baseSpeedTiles` field + `setEffectiveSpeed()`; `setSpeedTiles` now re-tunes base+effective (Stage 2 kill-scaling path, spec §13.2).
- `GhostManager`: `SLOW_FLOOR = 0.3`; 7-arg `updateAll` applies per-tick ghost slowdown `base × (0.3 + 0.7·d/(1+d))`; 5-arg compat overload for AI unit tests; public static `proximitySpeed(base, pacPx, pacPy, g)`; shared private `dispatch`.
- `GameLogic`: `PAC_BOOST = 1.0`; `applyProximitySpeeds()` (pac `base × (1 + 1/(1+d))`), `nearestGhostDist()` (shared by fear + speed); `tickStage1` reordered to apply speeds first; 100-cap removed from `tickFear` (unbounded above, spec §14.1).
- `spec.md`: §3.2 rows note §13.3; new §13.3 Proximity Speed Modulation; §14.1 unbounded; §14.2 `fear -= totalFear/9`; §6.1 Fear row; §16 tests 19–20. `Plan.md`: 3i clamp superseded note; new Commit 3j; 4a/4b/4c updated for base-speed + carried-over fear.
- `PelletTest`: ghosts cleared in the two exact-timing tests (isolation).
- `Stage1Test`: 34 checks (was 22) — `testFearUnbounded`, `testProximitySpeedFormula`, `testProximitySpeedInGame` replace `testFearClampsAt100`.
- All 194 headless tests pass.

### Commit 3i — Stage 1 spawn, fear proximity, death ✅
- `GameLogic`: `tickStage1(dt)` per spec §11.4 ordering (Pac-Man → ghosts → fear → collision → pellets); `tickFear(dt)` (proximity model, `BASE_FEAR_RATE = 15.0`, `fearValue` double accumulator, clamp 0–100); `checkGhostCollision()` (AABB, sprite-matched box sizes). `reset()` zeroes `fearValue`.
- `src/tests/Stage1Test.java`: 22 headless checks — spawn separation, objective, fear zero/no-ghosts, fear increase, fear clamp 100, same-tile death, no-collision-when-apart, restart, death freeze.
- `PacManMoveTest`/`VerticalMoveTest`: ghosts cleared after start (isolate movement from the new death behavior).
- All 182 headless tests pass (22 Stage1 + 13 Patroller + 30 Ambusher + 21 Hunter + 27 Ghost + 25 Pellet + 23 Path + 13 PacManMove + 8 VerticalMove).
- **Full Stage 1 is now playable end to end**: collect all 99 pellets → STAGE2 stub; ghost contact → DEATH screen; R restarts cleanly. Phase 3 complete.
