# Pac-Man: Revenge — Build Plan (Commit by Commit)

This plan implements the game described in [`spec.md`](spec.md:1) incrementally,
following the required top-level order:

1. Main / title menu
2. General game stage shell + maze positioning
3. Stage 1 — Classic Pac-Man
4. Stage 2 — Revenge
5. Final Sequence (Sub-Phases A, B, C)

Each numbered item below is a single git commit (unless split into `a`/`b`/`c`
sub-commits for clarity). Commits are deliberately small and each one leaves the
project in a runnable state (`java Main.java`). Pure game logic is kept free of
Swing so it stays testable per spec §11.1.

---

## Conventions Used Throughout

- **Package layout** matches spec §11.2: `Main`, `game/`, `ui/`, `tests/`.
- **Coordinate system**: everything is tile-grid based. A `Point(col, row)` is a
  tile; pixel position = `(col * TILE, row * TILE)` plus a fractional offset for
  smooth motion.
- **TILE = 26px** (chosen from spec §12.1 range 24–28).
- **Grid = 17 cols × 13 rows** (chosen from spec §12.1 range 15–19 × 13–15).
  Maze pixel size = `17*26 = 442` wide × `13*26 = 338` tall.
- **Game loop** = `javax.swing.Timer` at 16 ms (~60 FPS). Tick order (spec §11.4):
  `input -> updatePositions -> collisions -> hudValues -> phaseTransitions -> repaint`.
- **Delta time**: store `elapsed` seconds in `GameLogic` so timers (10s rounds,
  5s wait, guilt, fear) are accurate to <100 ms (spec §18).
- **No build tool** — compile/run with `javac`/`java` from `src/` (spec §11.3).

---

## Phase 1 — Main / Title Menu

### Commit 1a — Project skeleton + window
- Create `src/Main.java` with `public static void main` that builds the UI on the
  EDT (`SwingUtilities.invokeLater`).
- Create `src/ui/GameFrame.java`: `JFrame`, fixed size **800×700** (`setResizable(false)`),
  title `"Pac-Man: Revenge"`, dark background `#0a0a1a`, default close = exit.
- Create `src/ui/GamePanel.java`: `JPanel` subclass, `setPreferredSize(800,700)`,
  `setBackground(#0a0a1a)`, empty `paintComponent` that just clears.
- `Main` adds the panel to the frame and shows it.
- **Verify**: an empty dark 800×700 window titled "Pac-Man: Revenge" opens.

### Commit 1b — Font loader
- Create `src/ui/FontLoader.java`: static `loadPixelFont()` that tries to read a
  bundled `"Press Start 2P"` TTF via `Font.createFont`, falling back to
  `new Font("Monospaced", Font.BOLD, 16)` if the file is missing (spec §7.2).
- Expose `FontLoader.title()`, `.hud()`, `.objective()` sized variants.
- **Verify**: a temporary `System.out` of the resolved font family name.

### Commit 1c — Game state enum + state machine shell
- Create `src/game/GameState.java` enum:
  `TITLE, STAGE1, STAGE2, MONSTER_REVEAL, SUB_PHASE_A, SUB_PHASE_B, SUB_PHASE_C, DEATH, WIN`.
- Create `src/game/GameLogic.java`: holds `GameState state`, a `tick(double dt)`
  method (currently only advances animation timers), and `handleDirection`/
  `handleRestart`/`handleStart` entry points. Defaults `state = TITLE`.
- `GamePanel` owns a `GameLogic` and forwards to a `SpriteRenderer`/paint phase
  that switches on `state` (placeholder text per state for now).
- **Verify**: typing shows `TITLE`; pressing any key calls `handleStart()`.

### Commit 1d — Title screen rendering
- In `GamePanel.paintComponent`, when `state == TITLE`, draw via a
  `drawTitle(Graphics2D)` helper:
  - Big pixel-font title "PAC-MAN: REVENGE" centered in the upper third.
  - Instructions block: movement (Arrows/WASD), premise line, and a blinking
    "Press ENTER to start" prompt (blink = `(elapsed*2)%1 < 0.5`).
- Wire a `KeyListener` (in `GamePanel`, `setFocusable(true)`, `requestFocus`):
  on `TITLE`, **any** key → `state = STAGE1` (spec §10 TITLE trigger); `R` always
  routes to `handleRestart`.
- **Verify**: title renders, blinking prompt, any key advances state (stage 1 is
  still a placeholder until Phase 3).

### Commit 1e — Death & Win screens (render-only)
- Add `drawDeath(Graphics2D)` ("CAUGHT" + "Press R to restart") and
  `drawWin(Graphics2D)` (victory message + final `Guilt` value + "Press R to play
  again"), both reachable by temporarily forcing `state` for testing.
- **Verify**: forcing each state shows the correct screen; `R` from either resets
  to `TITLE` via `GameLogic.reset()` (which at this point just sets `state=TITLE`).

---

## Phase 2 — General Game Stage Shell + Maze Positioning

### Commit 2a — Maze model
- Create `src/game/Maze.java`:
  - `int[][] tiles` using constants `WALL=0, FLOOR=1`.
  - Constructors load a layout from a `String[]` map (so Stage 1 layout is data,
    reused for all phases per spec §5.1/§12.3).
  - Accessors: `cols()`, `rows()`, `isWall(c,r)`, `isFloor(c,r)`,
    `randomFloorTile(Random)`, and a list of all floor `Point`s.
  - `reset()` to restore pellets (used by restart).
- Author the **Stage 1 map** (spec §12.1): compact, classic-inspired, fully
  enclosed (no tunnel wrap, spec §18), with a lower-center Pac-Man spawn lane and
  an upper-center open spawn region for ghosts.
- **Verify**: a tiny `main`/test prints the grid dimensions and a count of floor tiles.

### Commit 2b — Render the maze, positioned correctly
- Create `src/ui/SpriteRenderer.java` with `drawMaze(Graphics2D, Maze, int originX, int originY)`:
  WALL tiles = blue rounded rectangles; FLOOR = dark background (no fill).
- In `GamePanel`, compute `mazeOrigin`:
  - `originX = (800 - mazePixelWidth)/2`  → horizontally centered.
  - `originY` so the maze sits in the **lower half, starting somewhat below the
    midpoint** (spec §7.3): e.g. `originY = 700 - mazePixelHeight - 70` leaving
    room for the objective line beneath it and a tall empty upper third.
- **Verify**: in STAGE1 (still mostly empty) the maze block is centered and low,
  with a large empty upper third reserved for the later monster.

### Commit 2c — HUD model + corner/ objective placement
- Create `src/game/HudModel.java`: fields `int pellets`, `int fear`, `int guilt`,
  `String objective`, plus `showGuilt` flag.
- Create `drawHud(Graphics2D)` in `SpriteRenderer`:
  - **Statistics corner** upper-left: `Pellets: n`, `Fear: n` each on its own line
    (spec §6.3), pixel font.
  - `Guilt: n` drawn only when `showGuilt` is true.
- Create `drawObjective(Graphics2D)`: current objective text **beneath the maze,
  right-aligned** (spec §6.3 / §7.3).
- **Verify**: HUD shows `Pellets: 0` / `Fear: 0` top-left, placeholder objective
  bottom-right; zones line up with the layout table in spec §7.3.

### Commit 2d — Game loop timer + input plumbing
- In `GamePanel`, start a `javax.swing.Timer(16, ...)` on entering any play state:
  it calls `gameLogic.tick(dt)` then `repaint()`. Stop timer on TITLE/DEATH/WIN
  only as needed (keep running for blinking).
- Extend the `KeyListener` to map `↑↓←→ W A S D` → `Direction` enum and call
  `gameLogic.handleDirection(dir)`.
- Add a debug Pac-Man placeholder (yellow square) that moves in the last direction
  with wall blocking, to confirm input + grid movement before Phase 3.
- **Verify**: square moves, stops at walls, `R` restarts to TITLE.

---

## Phase 3 — Stage 1 (Classic Pac-Man)

### Commit 3a — PacMan entity + smooth movement
- Create `src/game/pacman/Pacman.java`: `Point tile`, `double px,py` (pixel or
  fractional-tile position), `Direction facing`, `double speedTiles = 3.0`
  (spec §13.1), `int animFrame`, `Color color = YELLOW`.
- Movement: keep pressing-direction logic from spec §8 — moves in last direction
  until a wall; new direction allowed when it lines up with tile centers (cornering
  feel). Implement sub-tile stepping in `tick(dt)`: advance along `facing` by
  `speed*dt`, stop exactly against walls.
- **Verify**: yellow Pac-Man glides the corridors, slides along walls, no clipping.

### Commit 3b — Pac-Man mouth animation
- In `SpriteRenderer.drawPacman`, draw a wedge whose open-angle oscillates over
  ~4 frames using `animFrame = (int)(elapsed*8)%4`, rotated to `facing`
  (spec §3.2, §7.4).
- **Verify**: mouth opens/closes while moving (and can idle open).

### Commit 3c — Pellets: placement, collection, counter
- Add to `Maze` a parallel `boolean[][] pellet` set true on floor tiles per the
  map (one pellet per designated tile, spec §3.2). Expose `totalPelletCount`.
- In `GameLogic.tick` for STAGE1: if Pac-Man is centered on a pellet tile → clear
  it, `hud.pellets++`.
- Render pellets as small white/yellow dots (centered, ~3px radius) in
  `drawMaze`/`drawPellets`.
- **Verify**: `Pellets:` counter rises as dots vanish; eating all triggers the
  STAGE1→STAGE2 transition stub (real handoff in Phase 4).

### Commit 3d — Ghost entity + rendering + bobbing animation
- Create `src/game/ghosts/Ghost.java`: `Point tile`, `px,py`, `double speedTiles`,
  `Color color`, `boolean small`, `Behavior behavior` (enum `HUNTER, AMBUSHER,
  PATROLLER`), `boolean alive`, `boolean moving`.
- In `SpriteRenderer.drawGhost`: classic dome + wavy skirt; animate the skirt /
  bob by `phase = (int)(elapsed*6 + id)%2` (spec §7.4 at least one animated ghost).
- Create `src/game/ghosts/GhostManager.java`: list of ghosts, `updateAll`,
  `isAnyAlive`, pass-through (no ghost–ghost collision handled by simply never
  testing ghost vs ghost, spec §3.2).
- **Verify**: 3 ghosts render and bob; they don't block each other if overlapping.

### Commit 3e — Pathfinding (BFS) helper
- Add `src/game/Maze.pathNextStep(Point from, Point to)` returning the first tile
  of a shortest path over floor tiles (BFS, 4-neighbors, spec §3.3). Recomputed
  when a ghost reaches a new tile center.
- **Verify**: unit-testable; returns null when unreachable, valid neighbor otherwise.

### Commit 3f — Hunter AI
- Hunter: target = Pac-Man's **current** tile; on reaching a tile center, call
  `pathNextStep`, set facing, step one tile toward Pac-Man (spec §3.3).
- **Verify**: Hunter reliably homes in on Pac-Man through corridors.

### Commit 3g — Ambusher AI
- Ambusher: compute predicted tile = Pac-Man tile projected `AMBUSHER_LOOKAHEAD = 3`
  tiles along `facing`, clamped at walls (spec §3.3 + tunable constant). Then BFS to
  that predicted tile.
- **Verify**: Ambusher cuts toward where Pac-Man is heading, not his current tile.

### Commit 3h — Patroller AI
- Patroller: at each tile center, gather non-wall neighbor directions excluding a
  reversal-when-alternatives-exist rule; pick one at random (spec §3.3 wander).
- **Verify**: Patroller roams, never targets Pac-Man.

### Commit 3i — Stage 1 spawn, fear proximity, death on contact
- Spawn 1 Hunter (red), 1 Ambusher (pink), 1 Patroller (cyan) in upper-center,
  well separated from Pac-Man (spec §12.1). Speed `2.5 tiles/s` (spec §13.1).
- Implement Fear for STAGE1 (spec §14.1): `proximity = 1/(1+distToNearestGhost)`,
  `fear += proximity*baseFearRate` per tick, clamped 0–100.
  (Superseded by commit 3j: fear is unbounded above.)
- Collision: Pac-Man pixel box overlaps a ghost box → `state = DEATH` (spec §3.4).
- Objective text set to "Collect all pellets".
- **Verify**: full Stage 1 is playable end to end — collect all → (stub) advance;
  touched → DEATH screen; R restarts cleanly.

### Commit 3j — Proximity speed modulation + unbounded fear
- Add `baseSpeedTiles` to `PacMan` and `Ghost` (spec §13.3): the base is re-tuned
  only by `setSpeedTiles` (Stage 2 kill-scaling); a new `setEffectiveSpeed` holds
  the per-tick modulated value the advance loops consume.
- `GhostManager`: new 7-arg `updateAll(dt, maze, pacCol, pacRow, pacFacing, pacPx,
  pacPy)` applies per tick
  `ghostSpd = base × (SLOW_FLOOR + (1−SLOW_FLOOR)·d/(1+d))`, `SLOW_FLOOR = 0.3`;
  5-arg compat overload keeps the AI unit tests at base speed.
- `GameLogic`: `applyProximitySpeeds()` sets
  `pacSpd = base × (1 + PAC_BOOST/(1+d))`, `PAC_BOOST = 1.0` (up to 2× at d=0).
  **Revised** (spec §13.3 update, 2026-12-14): `pacSpd = base × (PAC_FAR_FACTOR
  + (PAC_NEAR_FACTOR−PAC_FAR_FACTOR)/(1+d))`, `PAC_FAR_FACTOR = 0.5`,
  `PAC_NEAR_FACTOR = 3.0` — Pac-Man is slower when ghosts are far (0.5× base)
  and surges past the old 2× ceiling (3× at contact); full base when no ghost
  is alive. Ghost curve unchanged (full base far → 0.3× floor at contact).
- Fear (spec §14.1/§14.2): the 100 clamp is removed — fear is unbounded above,
  floored at 0; Stage 2 will drop `totalFearAtStageStart/9` per kill (9 kills → 0).
- `PelletTest`: `ghosts().clear()` in the two exact-timing tests (boost would
  break the 1-tile-per-`tick(1/3 s)` assumption).
- **Verify**: `Stage1Test` — `testFearUnbounded` (25 s @ 2 tiles → >100),
  `testProximitySpeedFormula` (pure math), `testProximitySpeedInGame` (one tick:
  pac 4.0, ghost 23/12, bases untouched).

---

## Phase 4 — Stage 2 (Revenge)

### Commit 4a — Stage 2 entry: red + faster Pac-Man
- On STAGE1 completion, `startStage2()`: Pac-Man `color = RED`,
  `baseSpeedTiles = 4.5` (spec §4.2 / §13.1; proximity modulation §13.3 applies
  on top each tick), reset Pac-Man to lower-center spawn.
- Objective text → "Make them pay." (spec §4.1).
- **Verify**: entering STAGE2 turns Pac-Man red and noticeably faster.

### Commit 4b — Nine ghosts in three groups (idle)
- GhostManager builds 9 ghosts: Group A=2 normal+1 small (orange, HUNTER),
  Group B (magenta, AMBUSHER), Group C (lime, PATROLLER); each small ghost is
  ~half tile size for render and collision (spec §4.3).
- Arrange three **adjacent groups** in the upper-center region.
- All start `moving=false` (Idle Phase, spec §4.4.1). Fear carries over from
  Stage 1 (unbounded, commit 3j) and `hud.showGuilt=false`.
- Groups determine color/layout only — the Stage 2 AI is the shared FLEE
  behavior (spec §4.4.2, revised): all nine run away from Pac-Man.
- **Verify**: 9 ghosts (6 normal, 3 small, three distinct group colors) sit still.

### Commit 4c — Contact kills ghost + activation + speed scaling + death record
- In STAGE2, Pac-Man overlapping a ghost **permanently removes that ghost** and
  records its tile into `List<Point> deathPositions` (spec §4.4.4, §16 test 6).
- First kill flips all survivors `moving=true` (Active Phase, spec §4.4.2);
  each then flees Pac-Man (spec §4.4.2, revised — §3.3 group behaviors apply
  to Stage 1 only).
- Speed scaling on every kill: `speed = min(base + increment*kills, pacSpeed-0.1)`
  (spec §13.2). Pick `base=1.5`, `increment` so 8 kills lands just under 4.4.
- Fear on each kill: `fear -= totalFearAtStageStart/9`, clamped at 0
  (spec §14.2; all nine kills bring fear to exactly 0).
- Pac-Man **cannot** die in Stage 2 (spec §4.6) — remove STAGE1 death rule here.
- **Verify**: killing first ghost wakes the rest; ghosts get faster per kill but
  never outrun Pac-Man; Fear ticks down toward 0.

### Commit 4d — Stage 2 completion → 5s wait → MONSTER_REVEAL ✅
- When `deathPositions.size() == 9` (or `!isAnyAlive()`): set `state=MONSTER_REVEAL`
  and start a 5-second timer (spec §4.5). Save Stage 1's `hud.pellets` as
  `totalPelletsCollected` for Sub-Phase B (spec §3.6).
- **Implemented** (2026-12-14): `GameLogic` — `beginMonsterReveal()` (captures
  `totalPelletsCollected`, freezes pac facing/desired, stamps
  `monsterRevealStart = elapsed`), `tickMonsterReveal(dt)` (5 s hold →
  `SUB_PHASE_A`, pac parked at spawn), wired after `checkStage2Kills()` and in
  the `tick()` dispatcher; `handleSkipNext` STAGE2 branch reuses
  `beginMonsterReveal()`. Accessors `totalPelletsCollected()`,
  `monsterRevealStart()`. **Verify**: `Stage2Test` (73 headless checks, new) —
  full pipeline via real pellet entry (9 kills → reveal → 5 s hold → SUB_PHASE_A
  at spawn), pac frozen during hold, debug-skip route, reset clears new state.
  All 283 headless checks pass; JUnit `GameLogicTest` 56/56 (pre-existing
  ragged-rows test data fixed: `{"###","#.#"}` → `{"###","##"}`).

### Commit 4e — Stage 2 logic tests ✅
- Add `src/tests/GameLogicTest.java` covering the spec §16 Stage-2 cases that are
  pure logic: `testStage2FirstGhostTriggersActivation`, `testStage2SpeedScaling`,
  `testStage2SpeedCap`, `testDeathPositionsRecorded`,
  `testAllGhostsKilledTriggersTransition`.
- Document the JUnit console-standalone run command in the commit message / notes.
- **Implemented** (2026-12-14): five placeholder tests in `GameLogicTest.Stage2Tests`
  replaced with real assertions using the teleport-pac-onto-ghost pattern (same as
  `Stage2Test.killNextGhost`). Test 3: all 9 idle → kill one → 8 survivors
  `moving=true`. Test 4: base 1.5 → 1.86 → 2.22 after kills 1 & 2. Test 5: after
  8 kills all survivors ≤ 4.4; final survivor exactly 4.38. Test 6: 3 kills →
  `deathPositions` grows by 1 each, recorded `Point` == killed ghost's final tile.
  Test 7: kill all 9 → `MONSTER_REVEAL` immediately; 4.9 s hold verified;
  crosses 5 s → `SUB_PHASE_A`.
- **Verify**: JUnit `GameLogicTest` 56/56 pass. Run:
  `cd src && javac -cp lib/junit-jupiter-api-5.10.2.jar -d /tmp/junit-out game/*.java game/pacman/*.java game/ghosts/*.java tests/GameLogicTest.java && java -jar lib/junit-platform-console-standalone-1.10.2.jar --class-path /tmp/junit-out --select-class tests.GameLogicTest`

---

## Phase 5 — Final Sequence

### Commit 5a — Monster Reveal render ✅
- Create `SpriteRenderer.drawMonster`: huge **green** Pac-Man-like monster with
  **red eyes** and a **screaming (wide open) mouth**, static, drawn into the dark
  upper third (spec §5.1). No collision, no movement — purely decorative (§18).
- During MONSTER_REVEAL/SUB_PHASE_*, maze remains identical; only the monster and
  HUD change.
- **Verify**: after the 5s wait the monster is painted up top; walking into it does nothing.
- **Implementation notes**: `drawMonster(g, cx, cy, size)` = green `#33cc33` `fillArc`
  body with a 150° mouth gap centered at AWT 270° (down, toward the player) + red
  `#ff2222` eyes with black pupils. GamePanel adds a shared
  `MONSTER_REVEAL/SUB_PHASE_A/B/C` case: maze + monster at `(W/2, 150)` size 200 +
  HUD + objective + pac; no ghosts. Headless `tests/MonsterRenderProbe` (6/6)
  renders the exact draw calls and samples pixels to confirm green monster in the
  upper third, downward-open mouth, and intact maze below. JUnit 56/56, Stage2Test 73/73.

### Commit 5b — Sub-Phase A: safe-square survival (3×10s rounds) ✅
- Create `src/game/FinalSequence.java` to hold sub-phase logic, driven by
  `GameLogic` per state. Add fields: `round`, `roundTimer`, `safeSquare`, `flashTimer`.
- Each round (spec §5.2, user-directed change): pick a random **maze-corner
  floor tile** — (1,1), (15,1), (1,11), (15,11) — as `safeSquare`, drawn as a
  **green-outlined square** (distinct, spec §7.4).
- 10-second round timer; at expiry trigger a **white flash ~1s** covering the maze
  **except** the safe-square tile (spec §5.2 / §18). If Pac-Man is **not** on the
  safe tile at flash fire → `DEATH` (spec §16 test 9).
- Three rounds → `SUB_PHASE_B`. Fear rises ~10/s through the whole Final Sequence
  (spec §5.2, §14.3).
- Objective text → "Reach the safe square before the flash."
- **Verify**: 3 timed rounds; standing on green survives; being elsewhere at the
  flash kills; flash visibly spares the green tile.

### Commit 5c — Sub-Phase B: pellet restoration
- On entering SUB_PHASE_B (spec §5.3): reset `hud.pellets` display to
  `totalPelletsCollected`; maintain `Set<Point> restored`.
- First time Pac-Man enters a floor tile not in `restored` → drop a yellow pellet
  there and **decrement** `hud.pellets`; re-entry does nothing (no duplicates,
  spec §16 test 10/11). Completion when restored count == `totalPelletsCollected`
  → `SUB_PHASE_C`.
- Objective text → "Restore the pellets."
- **Verify**: walking the maze progressively re-lights pellets; counter drops to 0
  exactly when the right number restored; revisits are free.

### Commit 5d — Sub-Phase C: guilt countdown + ending
- On SUB_PHASE_C (spec §5.4): set `hud.showGuilt=true`, start 10s countdown,
  `guilt(t) = baseRate * t^2` with `baseRate=5` (→ ~500 at t=10, spec §15.1).
  Display `Guilt` large/red prominently. No safe square.
- Countdown ends: full-screen white flash → reveal **grey non-interactive ghosts**
  at each recorded `deathPositions` tile (spec §5.4.2, §18) → big red `Guilt`
  value → ~2s **fade to black** → `WIN` (spec §18 fade timing).
- Objective text → "You thought your guilt would save you."
- **Verify**: guilt visibly accelerates; ending shows grey ghosts at the exact
  Stage-2 kill spots, then fades to the Win screen.

### Commit 5e — Final-sequence logic tests
- Extend `GameLogicTest` with the remaining spec §16 cases:
  `testSafeSquarePlacement`, `testMissedSafeSquareDeath`,
  `testPelletRestorationNoDuplicates`, `testPelletRestorationCount`,
  `testGuiltAcceleratingRate`, `testFearRapidlyIncreasesInFinalSequence`, plus the
  Stage-1 set (`testStage1PelletCollection`, `testStage1CollisionDeath`,
  `testHunterMovesTowardPacman`, `testAmbusherTargetsPrediction`,
  `testPatrollerDoesNotTargetPacman`, `testGhostsPassThroughEachOther`,
  `testRestartResetsAll`) to reach 10+ tests.
- **Verify**: full test suite green via JUnit console launcher.

---

## Phase 6 — Polish, Edge Cases & Docs

### Commit 6a — Restart consistency + edge-case sweep
- Confirm `R` from **every** state calls `GameLogic.reset()` restoring: phase,
  Pac-Man color/speed/position, all ghosts, pellet set + counter, fear, guilt,
  death positions, sub-phase timers, and the `totalPelletsCollected` carry-over
  (spec §18 restart behavior). Run `testRestartResetsAll`.
- Re-check §18 table: monster non-lethal, no ghost spawn in Final Sequence
  (except grey reveal), no wrap, multiple ghosts per tile allowed, new random safe
  square each round, stationary Stage-2 ghosts still killable.
- **Verify**: complete run TITLE→WIN twice with no leftover state on the 2nd run.

### Commit 6b — Visual/feel polish
- Tune tile size, maze origin, blink/flash/fade timings, ghost bob, Pac-Man
  mouth frames until spec §7.4 + §18 timings read well on the 800×700 canvas.
- **Verify**: a clean end-to-end playthrough is readable and the horror beat lands.

### Commit 6c — README
- Create `README.md` per spec §17: title + blurb, **How to run** (`java Main.java`
  from `src/`), **Controls** (Arrows/WASD + R), **How to run tests** (JUnit console
  standalone command), **Requirements** (Java 11+, no Maven/Gradle), and a brief
  gameplay overview of the three phases.
- **Verify**: instructions reproduce a working run from a fresh checkout.

---

## Summary Table

| Phase | Commits | Delivers |
|-------|---------|----------|
| 1 Menu | 1a–1e | Window, font, state machine, title/death/win screens, key-to-start |
| 2 Stage shell | 2a–2d | Maze model + positioned render, HUD zones, game loop + input |
| 3 Stage 1 | 3a–3j | Pac-Man anim, pellets, 3 ghost AIs, fear (unbounded), death, proximity speeds |
| 4 Stage 2 | 4a–4e | Red fast Pac-Man, 9 grouped idle→active ghosts, speed scaling, death record, 5s wait |
| 5 Final | 5a–5e | Monster reveal, safe-square rounds, pellet restoration, guilt countdown + ending |
| 6 Polish | 6a–6c | Restart/edge-case sweep, visual tune, README |

Tests are introduced alongside the phases they cover (4e, 5e) so the
"10+ JUnit tests over pure logic" requirement in spec §16 is met incrementally
rather than all at the end.
