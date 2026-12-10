# Pac-Man: Revenge — Game Specification

## 1. Overview

**Pac-Man: Revenge** is a two-phase maze game built in Java Swing that begins as a familiar, compact Pac-Man experience and transitions into a surreal revenge/horror sequence. The game is a single-player arcade experience with deterministic mechanics, clear UI feedback, and a dramatic narrative arc told through gameplay.

---

## 2. Game Structure

The game consists of three sequential phases:

1. **Stage 1 — Classic Pac-Man**
2. **Stage 2 — Revenge**
3. **Final Sequence** (three sub-phases)

Each phase transitions automatically when its completion condition is met.

---

## 3. Stage 1 — Classic Pac-Man

### 3.1 Objective
Navigate a compact maze, collect all ordinary pellets, and avoid three ghosts. Clear the level in approximately one minute.

### 3.2 Mechanics

| Element | Behavior |
|---------|----------|
| **Pac-Man** | Yellow, animated (mouth open/close cycle). Starts at a fixed spawn position. Controlled by arrow keys or WASD. Wall collision prevents movement into walls. |
| **Pellets** | Small, static, white/yellow dots placed on floor tiles. One pellet per designated tile. Collecting a pellet increments the `Pellets` counter. |
| **Ghosts (×3)** | Distinctly colored (e.g., red, pink, cyan). Each uses a simple AI (random valid direction, biased toward Pac-Man). Animated (e.g., bobbing or undulating). No frightened/power-pellet mechanics exist in this stage. |
| **Walls** | Readable, visually distinct from floor. Blue or similar dark-toned tiles forming the maze boundary and interior structure. |
| **Floor** | Dark background tiles where Pac-Man, ghosts, and pellets can exist. |

### 3.3 Death Condition
Pac-Man's bounding position overlaps a ghost's bounding position → **Death Screen**.

### 3.4 Completion Condition
All pellets collected → Transition to Stage 2.

### 3.5 Constraints
- No power pellets.
- No frightened-ghost behavior.
- The total number of pellets collected is recorded as `totalPelletsCollected` for use in the Final Sequence.

---

## 4. Stage 2 — Revenge

### 4.1 Objective
Kill all nine ghosts. Displayed objective text: **"Make them pay."**

### 4.2 Pac-Man Changes

| Property | Value |
|----------|-------|
| Color | Red |
| Speed | Faster than Stage 1 (e.g., 1.5× Stage 1 speed) |
| Animation | Continues mouth open/close cycle |

### 4.3 Ghost Setup

Nine ghosts are arranged in **three adjacent groups** at the start of the stage.

| Group | Composition | Color |
|-------|-------------|-------|
| Group A | 2 large ghosts + 1 small ghost | All share color A (e.g., orange) |
| Group B | 2 large ghosts + 1 small ghost | All share color B (e.g., magenta) |
| Group C | 2 large ghosts + 1 small ghost | All share color C (e.g., lime) |

- **Large ghosts**: Visibly larger sprite/tile size than Pac-Man.
- **Small ghosts**: Visibly smaller sprite/tile size than Pac-Man.

### 4.4 Ghost Behavior

1. **Idle Phase**: All nine ghosts remain completely stationary until Pac-Man kills the first ghost.
2. **Active Phase**: After the first ghost is killed, all remaining ghosts move **independently** (no longer grouped). They use simple wandering or evasive AI (may attempt to flee Pac-Man).
3. **Speed Scaling**: Each time a ghost is killed, all surviving ghosts' speed increases incrementally, but **never exceeds Pac-Man's speed**.
4. **Death**: When Pac-Man's position overlaps a ghost's position, that ghost is **permanently removed**. Its death position (tile coordinates) is recorded in an ordered list.

### 4.5 Completion Condition
All nine ghosts killed → Wait **5 seconds** → Transition to Final Sequence.

### 4.6 Death Condition
None in Stage 2. Contact kills the ghost, not Pac-Man.

### 4.7 Fear Mechanic (Stage 2)
- `Fear` decreases as ghosts are killed.
- When `Fear` reaches 0, the Final Sequence begins (after the 5-second wait).
- `Fear` never goes below 0.

---

## 5. Final Sequence

### 5.1 Monster Reveal

After the 5-second wait post-Sta
ge 2 completion:
- A **huge, stationary green Pac-Man-like monster** with **red eyes** and a **screaming mouth** appears in the **dark upper third** of the screen.
- The monster is **purely decorative**: it never moves, chases, attacks, or collides with Pac-Man.
- The monster **cannot kill the player**.
- The maze is reconfigured as an **encounter box**: a simple, open, symmetric arena with walls only on the perimeter (minimal interior obstacles).

### 5.2 Sub-Phase A — Safe Square Survival

**Objective text**: "Reach the safe square before the flash."

The player must survive **three (3) rounds**:

| Round | Duration | Mechanic |
|-------|----------|----------|
| 1 | 10 seconds | Before the timer ends, a **green-outlined safe square** appears at a **random** floor tile. The player must be standing on it when the flash occurs. |
| 2 | 10 seconds | Same as Round 1. |
| 3 | 10 seconds | Same as Round 1. |

- At the end of each 10-second round, the **full screen flashes white** except the safe square tile (which remains unflashed/dark, or is highlighted in green).
- If Pac-Man is **not** on the safe square when the flash fires → **Death Screen**.
- Ghosts are **not** present during this sub-phase (or are non-interactive).
- `Fear` rises rapidly at ~10 units per second during the entire Final Sequence.

### 5.3 Sub-Phase B — Pellet Restoration

**Objective text**: "Restore the pellets."

- Pac-Man must "restore" pellets by walking over each floor tile in the encounter box.
- The **first time** Pac-Man enters a floor tile, a **yellow pellet is dropped** onto that tile (if that tile has not already been restored).
- **No duplicates**: if Pac-Man re-enters a tile that already has a restored pellet, nothing happens.
- The `Pellets` counter **decreases** with each restored pellet.
- Completion: the number of restored pellets equals `totalPelletsCollected` from Stage 1.
- Ghosts are not present (or are non-interactive).

### 5.4 Sub-Phase C — Guilt Countdown

**Objective text**: "You thought your guilt would save you."

- A **10-second countdown** is displayed.
- **No safe square** is provided.
- `Guilt` counter becomes visible and **increases at an accelerating rate** (non-linear: e.g., quadratic or exponential growth over time).
- At the end of 10 seconds:
  1. Flash the **entire screen white**.
  2. Reveal **grey, non-interactive ghosts** at their **recorded death positions** from Stage 2.
  3. Display `Guilt` value prominently (red, large font).
  4. **Fade to black**.
  5. Display **Win Screen**.

---

## 6. HUD / Statistics

### 6.1 Persistent Counters (Always Visible During Play)

| Statistic | Display Rule | Behavior |
|-----------|-------------|----------|
| **Pellets** | Always visible | Increases in Stage 1 on collection. Decreases in Sub-Phase B on restoration. |
| **Fear** | Always visible | In Stage 1: rises faster when ghosts are nearby (distance-based). In Stage 2: decreases as ghosts are killed, clamped at 0. In Final Sequence: rises at ~10/second. |

### 6.2 Ending-Only Counter

| Statistic | Display Rule | Behavior |
|-----------|-------------|----------|
| **Guilt** | Visible **only** during Sub-Phase C and the ending reveal | Increases at an accelerating rate from 0. |

### 6.3 Objective Text

- Displayed **beneath** the statistics area, **above** the maze.
- Shows the **current phase objective** (e.g., "Collect all pellets", "Make them pay", "Reach the safe square before the flash", "Restore the pellets", "You thought your guilt would save you").

---

## 7. UI / Layout

### 7.1 Window

- **Fixed-size** Java Swing `JFrame` (e.g., 800×700 pixels).
- Not resizable.
- Title: "Pac-Man: Revenge".

### 7.2 Background

- Dark background throughout (e.g., black or very dark blue `#0a0a1a`).
- Retro arcade / pixel font for all text (e.g., "Press Start 2P" or equivalent monospace pixel font; fallback to `Monospaced` bold if pixel font unavailable).

### 7.3 Layout Zones (Top to Bottom)

| Zone | Screen Area | Contents |
|------|-------------|----------|
| **Upper Third** | ~Top 33% of window | Mostly empty during Stages 1–2. Monster appears here during Final Sequence. |
| **Statistics Corner** | Top-right corner | `Pellets`, `Fear`, and (during ending) `Guilt` counters. |
| **Objective Bar** | Beneath statistics, above maze | Current objective text, horizontally centered. |
| **Maze Area** | Horizontally centered, lower half (starting somewhat below screen midpoint) | The playable maze/encounter box. |

### 7.4 Visual Requirements

- Readable walls (visually distinct tile color, clear maze boundaries).
- Distinct ghost colors per group in Stage 2.
- Animated Pac-Man (mouth open/close frame cycle, ~4 frames).
- At least one animated ghost (e.g., bobbing, undulating skirt, or eye-tracking).
- The green-outlined safe square must be visually distinct and clear.
- White flash effect fills the entire maze area (screen) except the safe square.

---

## 8. Controls

| Input | Action |
|-------|--------|
| **↑ / W** | Move up |
| **↓ / S** | Move down |
| **← / A** | Move left |
| **→ / D** | Move right |
| **R** | Restart entire game (resets to title screen or Stage 1 start) |

- Movement is grid-based (tile-aligned) or smooth with collision detection against walls.
- Pac-Man moves in the last pressed direction until a wall is encountered or a new direction is input.
- Ghosts do not respond to player input.

---

## 9. Game Screens

### 9.1 Title Screen
- Game title: "Pac-Man: Revenge" (or a stylized name).
- Instructions: movement controls, brief premise, and a "Press any key to start" or "Press ENTER to start" prompt.

### 9.2 Death Screen
- Displayed when Pac-Man dies (Stage 1 ghost contact, or missing safe square in Final Sequence).
- Shows a death message.
- "Press R to restart" prompt.

### 9.3 Win Screen
- Displayed after the Final Sequence ends with the fade-to-black.
- Shows a win/victory message, final `Guilt` value, and possibly pellet count.
- "Press R to play again" prompt.

---

## 10. Game State Machine

```
TITLE → STAGE1 → STAGE2 → MONSTER_REVEAL → SUB_PHASE_A → SUB_PHASE_B → SUB_PHASE_C → WIN
                                    ↓                                        ↓
                                  DEATH                                    DEATH
```

| State | Transition Trigger |
|-------|--------------------|
| TITLE | Any key / Enter |
| STAGE1 | All pellets collected → STAGE2 |
| STAGE1 | Ghost contact → DEATH |
| STAGE2 | All 9 ghosts killed → MONSTER_REVEAL (after 5s wait) |
| MONSTER_REVEAL | 5s wait complete → SUB_PHASE_A |
| SUB_PHASE_A | 3 rounds survived → SUB_PHASE_B |
| SUB_PHASE_A | Missed safe square → DEATH |
| SUB_PHASE_B | All pellets restored → SUB_PHASE_C |
| SUB_PHASE_C | 10s countdown complete → WIN |

---

## 11. Technical Architecture

### 11.1 Separation of Concerns

| Layer | Responsibility |
|-------|----------------|
| **Game Logic** | State machine, entity positions, collision detection, speed calculations, pellet tracking, ghost AI, fear/guilt math, phase transitions, death positions. Testable without Swing. |
| **Rendering** | Swing `JPanel` with `paintComponent`, sprite drawing, animations, flash effects, HUD drawing, screen states. |
| **Input** | Key listener → direction commands and restart, forwarded to game logic. |

### 11.2 Project Structure

```
src/
├── Main.java              # Entry point (public class Main with main method)
├── game/
│   ├── GameState.java     # Enum: TITLE, STAGE1, STAGE2, MONSTER_REVEAL, etc.
│   ├── GameLogic.java     # Core update loop, phase transitions, state management
│   ├── Maze.java          # Maze grid model, walls, floors, pellets
│   ├── pacman/
│   │   └── PacMan.java    # Position, direction, speed, animation frame, color
│   ├── ghosts/
│   │   ├── Ghost.java     # Base ghost: position, size, color, speed, alive, AI
│   │   └── GhostManager.java  # Manages groups, speed scaling, death recording
│   ├── FinalSequence.java # Safe square logic, pellet restore, guilt countdown
│   └── HudModel.java      # Pellets count, Fear value, Guilt value, Objective text
├── ui/
│   ├── GameFrame.java     # JFrame setup, fixed size, dark background
│   ├── GamePanel.java     # JPanel with paintComponent, rendering orchestration
│   ├── SpriteRenderer.java # Draws Pac-Man, ghosts, walls, pellets, monster
│   └── FontLoader.java    # Loads pixel/retro font
└── tests/
    └── GameLogicTest.java # 10+ JUnit tests for pure game logic
```

### 11.3 Runtime

- **Runnable in Ed** using: `java Main.java`
- **No Maven or Gradle.** All classes in the same project root or with simple relative imports.
- JUnit 5 (or JUnit 4) test file included; tests can be run with the JUnit console launcher or IDE.
- No external JAR dependencies beyond the JDK and a single JUnit platform console standalone JAR for testing.

### 11.4 Game Loop

- Timer-based update at ~60 FPS (Swing `javax.swing.Timer` or a dedicated thread with `Thread.sleep`).
- Each tick: update positions → check collisions → update HUD values → check phase transitions → trigger repaint.

---

## 12. Maze Design

### 12.1 Stage 1 Maze

- **Compact**: approximately 15–19 columns × 13–15 rows of tiles.
- Tile size: ~24–28 pixels per tile.
- Classic Pac-Man-inspired layout with clear paths, dead-ends, and a central spawn area.
- Pellets on most floor tiles, with walls blocking specific tiles.
- Pac-Man spawns in the lower-center area.
- Three ghosts spawn in the upper-center area, well separated from Pac-Man's starting position.

### 12.2 Stage 2 Maze

- Same maze layout as Stage 1 (or a new equally compact layout).
- Nine ghosts arranged in three adjacent groups in the upper-center region.
- Pac-Man spawns in the lower-center area.

### 12.3 Final Sequence Encounter Box

- Replaces the maze with a simple **open arena**: rectangular boundary walls, no (or minimal) interior walls.
- Dimensions fit the same tile grid for rendering consistency.
- Green-outlined safe square is placed randomly within the open floor area (not on a wall tile).

---

## 13. Speed & Scaling Details

### 13.1 Base Speeds

| Entity | Stage | Speed (tiles per second) |
|--------|-------|--------------------------|
| Pac-Man (yellow) | Stage 1 | ~3 tiles/sec |
| Pac-Man (red) | Stage 2+ | ~4.5 tiles/sec (1.5× Stage 1) |
| Ghosts (Stage 1) | Stage 1 | ~2.5 tiles/sec |
| Ghosts (Stage 2, initial) | Stage 2 | ~1.5 tiles/sec |
| Ghosts (Stage 2, max speed) | Stage 2 | Approaches but never exceeds Pac-Man (~4.4 tiles/sec) |

### 13.2 Ghost Speed Scaling Formula (Stage 2)

```
ghostSpeed = baseSpeed + speedIncrement × ghostsKilledCount
```
- `speedIncrement`: tuned so max speed (after 8 kills) is just under Pac-Man's speed.
- Hard cap: `ghostSpeed = Math.min(ghostSpeed, pacManSpeed - 0.1)`

---

## 14. Fear Calculation

### 14.1 Stage 1

- Fear increases when ghosts are near Pac-Man.
- Proximity factor: `proximity = 1 / (1 + distanceToNearestGhost)` or similar inverse-distance.
- Fear increment per tick: `fearDelta = proximity × baseFearRate`
- Fear range: 0–100 (displayed as integer).

### 14.2 Stage 2

- Fear **decreases** with each ghost killed: `fear -= 100 / totalGhosts` per kill (so 9 ghosts → fear reaches 0).
- Minimum: 0.
- If ghosts are nearby during Stage 2, fear does **not** increase (revenge theme reverses the dynamic).

### 14.3 Final Sequence

- Fear rises at a constant **10 units per second** regardless of ghost proximity.
- Displayed in HUD (may exceed 100; display raw value).

---

## 15. Guilt Calculation

- Guilt is 0 until Sub-Phase C begins.
- During Sub-Phase C (10 seconds), Guilt increases at an **accelerating rate**.

### 15.1 Accelerating Formula

```
guilt(t) = baseRate × t²
```

Where `t` is elapsed seconds since Sub-Phase C began, and `baseRate` is chosen to produce a satisfying large final value (e.g., `baseRate = 5` → after 10s: guilt = 500).

---

## 16. Testing Requirements

At least **10 JUnit tests** covering pure game logic (no Swing dependency):

| # | Test | Description |
|---|------|-------------|
| 1 | `testStage1PelletCollection` | Pac-Man collecting a pellet increments the counter and removes the pellet. |
| 2 | `testStage1CollisionDeath` | Ghost overlapping Pac-Man triggers DEATH state. |
| 3 | `testStage2FirstGhostTriggersActivation` | Killing the first ghost activates remaining ghosts (move = true). |
| 4 | `testStage2SpeedScaling` | Surviving ghost speed increases after each kill. |
| 5 | `testStage2SpeedCap` | Ghost speed never reaches or exceeds Pac-Man speed. |
| 6 | `testDeathPositionsRecorded` | Each ghost's death coordinates are appended to the death list. |
| 7 | `testAllGhostsKilledTriggersTransition` | Killing all 9 ghosts schedules MONSTER_REVEAL after 5 seconds. |
| 8 | `testSafeSquarePlacement` | Safe square is placed on a valid (non-wall) tile. |
| 9 | `testMissedSafeSquareDeath` | Being off safe square at flash time triggers DEATH. |
| 10 | `testPelletRestorationNoDuplicates` | Entering the same tile twice only drops one pellet. |
| 11 | `testPelletRestorationCount` | Restoring pellets correctly decrements the Pellets counter. |
| 12 | `testGuiltAcceleratingRate` | Guilt value at t=5 is less than at t=10, demonstrating acceleration. |
| 13 | `testFearRapidlyIncreasesInFinalSequence` | Fear increases at ~10/sec during the Final Sequence. |
| 14 | `testRestartResetsAll` | R-key restart resets game to initial state (all counters, positions, phase). |

---

## 17. README.md Requirements

The project `README.md` must include:

1. **Project title** and brief description.
2. **How to run**: `java Main.java` from the `src/` directory (or project root).
3. **Controls**: Arrow keys / WASD, R to restart.
4. **How to run tests** (e.g., using JUnit console launcher or IDE).
5. **Requirements**: Java 11+ (or whatever version), no Maven/Gradle.
6. **Brief gameplay overview** for the reader.

---

## 18. Edge Cases & Rules

| Rule | Detail |
|------|--------|
| Monster cannot kill | No collision check between Pac-Man and the green monster entity. |
| Ghosts in Final Sequence | Ghosts do not appear in the encounter box (except as grey ghosts in the ending reveal, non-interactive). |
| Pac-Man wrapping | No tunnel wrapping in this game (walls fully enclose the maze). |
| Multiple ghosts same tile | Permitted; no ghost–ghost collision. |
| Safe square reuse | Each round generates a new random position. |
| Stage 2 ghosts before activation | Cannot be killed by walking into them? No — they **can** be killed even while stationary (they just don't move). The first kill activates the rest. |
| Timer precision | 10-second timers should be accurate to within ±100ms. |
| Flash effect | Lasts ~1 second (brief white overlay), then fades back to normal. |
| Fade-to-black | ~2-second transition before Win Screen. |
| Restart behavior | R key available in every state. Resets `totalPelletsCollected`, all positions, counters, death records, phase to TITLE. |
