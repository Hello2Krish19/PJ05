# Zoo.md — Phase 2 handoff (commits 1a–2b done)

## What exists

| File | Role |
|------|------|
| `src/Main.java` | EDT entry point; `new GameFrame().setVisible(true)` |
| `src/ui/GameFrame.java` | 800×700, non-resizable, `#0a0a1a`, EXIT_ON_CLOSE; adds `GamePanel` |
| `src/ui/GamePanel.java` | All UI: timer, key listener, paint switch; maze origin constants |
| `src/ui/FontLoader.java` | `title()` 32pt / `hud()` 16pt / `objective()` 12pt, all bold; resolves PressStart2P TTF (resource or `.`/`..`/`fonts/` file), else MONOSPACED fallback |
| `src/ui/SpriteRenderer.java` | All sprite/maze drawing; `drawMaze(g2, maze, originX, originY)` — blue rounded-rect walls, unfilled floor |
| `src/game/GameState.java` | 9-value enum |
| `src/game/Direction.java` | `UP/DOWN/LEFT/RIGHT` |
| `src/game/Point.java` | Immutable `(col, row)` tile coordinate; proper `equals`/`hashCode`/`toString` |
| `src/game/Maze.java` | Tile-grid model; `WALL=0`/`FLOOR=1`/`TILE=26` constants; Stage 1 layout (17×13, 99 floor tiles); accessors `cols()`, `rows()`, `isWall`, `isFloor`, `inBounds`, `tile`, `floorTiles()`, `floorCount()`, `canMove`, `randomFloorTile(Random)`, `pixelWidth()`, `pixelHeight()`, `reset()` |
| `src/game/GameLogic.java` | Pure (no Swing): `state`, `elapsed`, `lastDirection`, `maze`; `tick(dt)`, `handleStart()`, `handleDirection(d)`, `handleRestart()`, `maze()`, `setState(s)` (debug/test forcing only) |

## Key implementation decisions (read before continuing)

**Game loop lives in `GamePanel`, started in its constructor, never stopped.**
`Timer(16ms)` with `setCoalesce(true)`. Each callback: compute `dt` from `System.nanoTime()` deltas (real elapsed seconds, not assumed 1/60), call `gameLogic.tick(dt)`, `repaint()`. Already running since 1d. **No need to start a timer in any later commit.**

**Focus model:** panel is `setFocusable(true)`; focus requested on EDT at construction and again after every keypress (`requestFocusInWindow()`).

**Key handling in `GamePanel.handleKey`:** `VK_R` → always `handleRestart()`. On `TITLE`, any other key → `handleStart()`. Otherwise arrow/WASD → `toDirection()` → `handleDirection()`. `toDirection(int)` already maps all 8 keys.

**`paintComponent` is a `switch (gameLogic.state())`:** `TITLE` → `drawTitle`, `STAGE1` → `renderer.drawMaze(...)`, `DEATH` → `drawDeath`, `WIN` → `drawWin`, default → "State: <name>" placeholder. Each draw method is a private helper taking `Graphics2D`; `drawCentered(g2, s, y)` is the shared text helper. New states get their own `case` as content is added.

**Maze origin (commit 2b):** `MAZE_ORIGIN_X = 179` (horizontally centered), `MAZE_ORIGIN_Y = 292` (lower half, 70px band below for objective line, upper third clear for monster). Computed as class constants in `GamePanel` from the fixed `17×Maze.TILE` / `13×Maze.TILE` dimensions.

**`GameLogic.maze` is created in `reset()`** — a fresh `Maze` instance per run. The `Maze` tile grid is immutable after construction; `reset()` on `Maze` is currently a no-op (pellet overlay reset arrives in 3c).

**`GameLogic.elapsed` only resets on `reset()` (R key / init) — not on TITLE→STAGE1.** So `elapsed` at STAGE1 start = time spent on title. If later commits use `elapsed` for gameplay timers, use a per-phase timer (the plan's `dt`-accumulated fields) rather than `elapsed` directly. `elapsed` is fine for pure animation (blinking) since it's periodic.

**Win screen currently hardcodes "Guilt: 500"** — replace with the real `HudModel.guilt` value in Phase 5.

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

## Conventions to keep

- Packages: `ui.*` for Swing, `game.*` for pure logic. No Swing imports in `game/`.
- Compile check: `javac Main.java ui/*.java game/*.java` from `src/` (tests excluded — they need the JUnit jar).
- `TILE = 26`, grid `17×13` — defined in `Maze.TILE` (static constant). `GamePanel` derives pixel dimensions from it.
- **Stale bytecode:** if behavior doesn't match edits, `find . -name "*.class" -delete` before recompiling.

## Next up: commit 2c (HUD model + corner/objective placement)

- Create `src/game/HudModel.java`: fields `int pellets`, `int fear`, `int guilt`, `String objective`, plus `showGuilt` flag.
- Add `drawHud(Graphics2D, HudModel)` and `drawObjective(Graphics2D, String)` to `SpriteRenderer`.
- Wire into `GameLogic` (add `HudModel hud` field, initialize in `reset()`).
- Add `case STAGE1` rendering: HUD top-left, objective beneath maze right-aligned.
