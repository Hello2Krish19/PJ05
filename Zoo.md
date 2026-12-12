# Zoo.md — Phase 2 complete (commits 1a–2d done)

## What exists

| File | Role |
|------|------|
| `src/Main.java` | EDT entry point; `new GameFrame().setVisible(true)` |
| `src/ui/GameFrame.java` | 800×700, non-resizable, `#0a0a1a`, EXIT_ON_CLOSE; adds `GamePanel` |
| `src/ui/GamePanel.java` | All UI: timer, key listener, paint switch; maze origin constants |
| `src/ui/FontLoader.java` | `title()` 32pt / `hud()` 16pt / `objective()` 12pt, all bold; resolves PressStart2P TTF (resource or `.`/`..`/`fonts/` file), else MONOSPACED fallback |
| `src/ui/SpriteRenderer.java` | Stateless drawing: `drawMaze(g2, maze, ox, oy)`, `drawHud(g2, hud)`, `drawObjective(g2, text, mazeRightX, belowMazeY)`, `drawDebugPacman(g2, col, row, ox, oy)` |
| `src/game/GameState.java` | 9-value enum |
| `src/game/Direction.java` | `UP/DOWN/LEFT/RIGHT` |
| `src/game/Point.java` | Immutable `(col, row)` tile coordinate; proper `equals`/`hashCode`/`toString` |
| `src/game/Maze.java` | Tile-grid model; `WALL=0`/`FLOOR=1`/`TILE=26` constants; Stage 1 layout (17×13, 99 floor tiles); accessors `cols()`, `rows()`, `isWall`, `isFloor`, `inBounds`, `tile`, `floorTiles()`, `floorCount()`, `canMove`, `randomFloorTile(Random)`, `pixelWidth()`, `pixelHeight()`, `reset()` |
| `src/game/HudModel.java` | Pure data: `int pellets`, `int fear`, `int guilt`, `String objective`, `boolean showGuilt`; `reset()` zeroes all fields |
| `src/game/GameLogic.java` | Pure (no Swing): `state`, `elapsed`, `lastDirection`, `maze`, `hud`, debug-pacman fields; `tick(dt)`, `handleStart()`, `handleDirection(d)`, `handleRestart()`, `maze()`, `hud()`, `pacCol()`, `pacRow()`, `setState(s)` |

## Key implementation decisions (read before continuing)

**Game loop lives in `GamePanel`, started in its constructor, never stopped.**
`Timer(16ms)` with `setCoalesce(true)`. Each callback: compute `dt` from `System.nanoTime()` deltas (real elapsed seconds, not assumed 1/60), call `gameLogic.tick(dt)`, `repaint()`. Already running since 1d. **No need to start a timer in any later commit.**

**Focus model:** panel is `setFocusable(true)`; focus requested on EDT at construction and again after every keypress (`requestFocusInWindow()`).

**Key handling in `GamePanel.handleKey`:** `VK_R` → always `handleRestart()`. On `TITLE`, any other key → `handleStart()`. Otherwise arrow/WASD → `toDirection()` → `handleDirection()`. `toDirection(int)` already maps all 8 keys.

**`paintComponent` is a `switch (gameLogic.state())`:** `TITLE` → `drawTitle`, `STAGE1` → `drawMaze` + `drawHud` + `drawObjective` + `drawDebugPacman`, `DEATH` → `drawDeath`, `WIN` → `drawWin`, default → "State: <name>" placeholder. New states get their own `case` as content is added.

**Maze origin (commit 2b):** `MAZE_ORIGIN_X = 179` (horizontally centered), `MAZE_ORIGIN_Y = 292` (lower half, 70px band below for objective line, upper third clear for monster). Computed as class constants in `GamePanel` from the fixed `17×Maze.TILE` / `13×Maze.TILE` dimensions.

**HUD placement (commit 2c, spec §7.3):**
- Statistics corner: upper-left, `HudModel` values drawn via `SpriteRenderer.drawHud(g2, hud)` starting at pixel `(12, 14)`, one line per counter (`Pellets: n`, `Fear: n`, `Guilt: n` when `showGuilt` is true, in red).
- Objective line: right-aligned beneath the maze, drawn via `SpriteRenderer.drawObjective(g2, text, mazeRightX, belowMazeY)`. `mazeRightX = MAZE_ORIGIN_X + MAZE_PX_W`, `belowMazeY = MAZE_ORIGIN_Y + MAZE_PX_H`; text sits at `belowMazeY + 20`.
- On `handleStart()`, `hud.objective` is set to `"Collect all pellets"` (placeholder — will be set properly in commit 3i alongside full Stage 1 setup).

**Debug Pac-Man placeholder (commit 2d):**
- Fields in `GameLogic`: `int pacCol`, `int pacRow` (tile position, spawn at 8,11), `Direction pacFacing` (null until first input), `double moveAccum` (sub-tile accumulator), constant `DEBUG_PAC_SPEED = 4.0` tiles/sec.
- `handleDirection(dir)` sets both `lastDirection` and `pacFacing` — the square moves in the most-recently-pressed direction (spec §8 "last pressed direction").
- `tick(dt)` in STAGE1 calls `tickDebugPacman(dt)`: accumulates `speed*dt`, steps one tile per unit accumulated, checks `maze.canMove` before each step. If blocked, `moveAccum` resets to 0 and the square stops until a new direction is pressed.
- `SpriteRenderer.drawDebugPacman(g2, col, row, ox, oy)` draws a solid yellow `fillRect` with 3px inset inside the tile.
- **This placeholder is removed in commit 3a** when the real `PacMan` entity with smooth sub-tile motion replaces it.
- Verified: LEFT from (8,11) walks to (1,11) — blocked at col-0 border wall. UP from (1,11) is immediately blocked (col 1 is not a gap column). RIGHT from (1,11) walks the full open row-11 corridor to (15,11) — blocked at col-16 border wall. R resets to TITLE at (8,11).

**`GameLogic.maze` and `GameLogic.hud` are both created in `reset()`** — a fresh instance per run. The `Maze` tile grid is immutable after construction; `Maze.reset()` is currently a no-op (pellet overlay reset arrives in 3c). `HudModel.reset()` zeroes all fields including `showGuilt`.

**`GameLogic.elapsed` only resets on `reset()` (R key / init) — not on TITLE→STAGE1.** So `elapsed` at STAGE1 start = time spent on title. If later commits use `elapsed` for gameplay timers, use a per-phase timer (the plan's `dt`-accumulated fields) rather than `elapsed` directly. `elapsed` is fine for pure animation (blinking) since it's periodic.

**Win screen currently hardcodes "Guilt: 500"** — replace with the real `gameLogic.hud().guilt` value in Phase 5.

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

- Packages: `ui.*` for Swing, `game.*` for pure logic. No Swing imports in `game/`.
- Compile check: `javac Main.java ui/*.java game/*.java` from `src/` (tests excluded — they need the JUnit jar).
- `TILE = 26`, grid `17×13` — defined in `Maze.TILE` (static constant). `GamePanel` derives pixel dimensions from it.
- **Stale bytecode:** if behavior doesn't match edits, `find . -name "*.class" -delete` before recompiling.

## Next up: Phase 3 — Stage 1 (commits 3a–3i)

### Commit 3a — PacMan entity + smooth movement
- Create `src/game/pacman/PacMan.java`: `int tileCol`, `int tileRow` (current tile), `double fracX`, `double fracY` (sub-tile offset 0.0–1.0), `Direction facing`, `double speedTiles = 3.0` (spec §13.1), `int animFrame`, `Color color = YELLOW`.
- **Remove** the debug-pacman fields from `GameLogic` and `drawDebugPacman` from `SpriteRenderer` / `GamePanel`.
- Movement in `GameLogic.tick` for STAGE1: advance along `facing` by `speed*dt` in tile-fraction units; when the accumulated fraction reaches 1.0, snap to the next tile (check `maze.canMove` first — if blocked, hold at 0.0 fraction).
- Cornering feel (spec §8): if `pacFacing != null` and Pac-Man is centered (fracX==fracY==0) and `maze.canMove(tile, pacFacing)` is true, switch to `pacFacing`. Otherwise keep moving in `facing`.
- Add `SpriteRenderer.drawPacMan(g2, pixelX, pixelY, size)` — solid yellow circle for now (mouth animation in 3b).
- In `GamePanel` case STAGE1: compute pixel position from `pacMan` tile + fraction, call `drawPacMan`.
- **Verify**: yellow circle glides smoothly at 3 tiles/sec, turns at tile centers, stops at walls.

### Commit 3b — Pac-Man mouth animation
- In `SpriteRenderer.drawPacMan`, replace the solid circle with a wedge (arc) whose open-angle oscillates over ~4 frames using `animFrame = (int)(elapsed*8)%4`, rotated to `facing` (spec §3.2, §7.4).
- **Verify**: mouth opens/closes while moving.

### Commit 3c — Pellets: placement, collection, counter
- Add to `Maze` a parallel `boolean[][] pellet` set true on floor tiles; expose `totalPelletCount`.
- In `GameLogic.tick` for STAGE1: if Pac-Man is centered on a pellet tile → clear it, `hud.pellets++`.
- Render pellets as small white/yellow dots (centered, ~3px radius) in `drawMaze`/new `drawPellets`.
- `Maze.reset()` now also restores the pellet overlay.
- **Verify**: `Pellets:` counter rises as dots vanish; eating all triggers the STAGE1→STAGE2 transition stub.

### Commit 3d — Ghost entity + rendering + bobbing
- Create `src/game/ghosts/Ghost.java`: `int tileCol`, `int tileRow`, `double fracX`, `double fracY`, `double speedTiles`, `Color color`, `boolean small`, `Behavior behavior` (enum `HUNTER, AMBUSHER, PATROLLER`), `boolean alive`, `boolean moving`.
- Create `src/game/ghosts/GhostManager.java`: list of ghosts, `updateAll`, `isAnyAlive`. No ghost–ghost collision (spec §3.2).
- In `SpriteRenderer.drawGhost`: classic dome + wavy skirt; animate by `phase = (int)(elapsed*6 + id)%2`.
- **Verify**: 3 ghosts render and bob.

### Commit 3e — BFS pathfinding helper
- Add `Maze.pathNextStep(Point from, Point to)` returning the first tile of a shortest path over floor tiles (BFS, 4-neighbors, spec §3.3). Returns null when unreachable.
- **Verify**: unit-testable; returns null when unreachable, valid neighbor otherwise.

### Commit 3f–3h — Ghost AIs
- **3f Hunter**: target = Pac-Man's current tile; on reaching tile center, call `pathNextStep`, step one tile toward Pac-Man.
- **3g Ambusher**: predicted tile = Pac-Man tile projected `AMBUSHER_LOOKAHEAD = 3` tiles along `facing`, clamped at walls; BFS to that tile.
- **3h Patroller**: at each tile center, gather non-wall neighbor directions excluding reversal-when-alternatives-exist; pick one at random.

### Commit 3i — Stage 1 spawn, fear proximity, death
- Spawn 1 Hunter (red), 1 Ambusher (pink), 1 Patroller (cyan) in upper-center row 1, well separated. Speed `2.5 tiles/s`.
- Fear for STAGE1 (spec §14.1): `proximity = 1/(1+distToNearestGhost)`, `fear += proximity*baseFearRate*dt`, clamped 0–100.
- Collision: Pac-Man pixel box overlaps ghost box → `state = DEATH`.
- Set `hud.objective = "Collect all pellets"` (replace the placeholder set in 2c).
- **Verify**: full Stage 1 playable — collect all → STAGE2 stub; touched → DEATH; R restarts.
