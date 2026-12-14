package ui;

import game.Direction;
import game.HudModel;
import game.Maze;
import game.Point;
import game.ghosts.Ghost;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.BasicStroke;
import java.util.Collection;
import java.util.List;

/**
 * All sprite/maze drawing (spec §11.1 Rendering layer).
 * <p>
 * Kept free of game-state knowledge: methods receive the data they need
 * (a {@link Maze}, a {@link HudModel}, an origin, etc.) so the same renderer
 * serves every phase. Pure Swing — never imported from {@code game/}.
 */
public class SpriteRenderer {

    /** Classic dark-toned wall blue (spec §3.2 / §7.4 "readable walls"). */
    private static final Color WALL_COLOR = new Color(0x3355ff);

    /** Small inset so adjacent wall tiles read as connected blocks. */
    private static final int WALL_INSET = 0;

    /** Corner radius for wall tiles (rounded rectangles per commit 2b). */
    private static final int WALL_ARC = 10;

    /** Line height for HUD statistics (spec §6.1). */
    private static final int HUD_LINE_H = 22;

    /** Left margin for the statistics corner (spec §7.3). */
    private static final int HUD_LEFT = 12;

    /** Top margin for the statistics corner (spec §7.3). */
    private static final int HUD_TOP = 14;

    /**
     * Draw the maze: WALL tiles as blue rounded rectangles; FLOOR tiles left
     * unfilled so the panel's dark background shows through (commit 2b).
     *
     * @param g        target graphics context
     * @param maze     maze model to render
     * @param originX  pixel x of the maze's top-left tile (0,0)
     * @param originY  pixel y of the maze's top-left tile (0,0)
     */
    public void drawMaze(Graphics2D g, Maze maze, int originX, int originY) {
        int tile = Maze.TILE;
        g.setColor(WALL_COLOR);
        for (int r = 0; r < maze.rows(); r++) {
            for (int c = 0; c < maze.cols(); c++) {
                if (maze.isWall(c, r)) {
                    int x = originX + c * tile + WALL_INSET;
                    int y = originY + r * tile + WALL_INSET;
                    g.fillRoundRect(x, y, tile - 2 * WALL_INSET, tile - 2 * WALL_INSET,
                            WALL_ARC, WALL_ARC);
                }
                // FLOOR: intentionally not filled — dark background remains.
            }
        }
    }

    /**
     * Commit 3c: draw all remaining pellets as small white/yellow dots
     * centered on their floor tiles (spec §3.2, §7.4).
     *
     * @param g        target graphics context
     * @param maze     maze model (provides pellet overlay)
     * @param originX  pixel x of the maze's top-left tile (0,0)
     * @param originY  pixel y of the maze's top-left tile (0,0)
     */
    public void drawPellets(Graphics2D g, Maze maze, int originX, int originY) {
        int tile = Maze.TILE;
        g.setColor(new Color(0xffffcc)); // warm white/yellow pellet
        int r = 3; // ~3px radius dot
        int d = 2 * r;
        for (int row = 0; row < maze.rows(); row++) {
            for (int col = 0; col < maze.cols(); col++) {
                if (maze.hasPellet(col, row)) {
                    int cx = originX + col * tile + tile / 2;
                    int cy = originY + row * tile + tile / 2;
                    g.fillOval(cx - r, cy - r, d, d);
                }
            }
        }
    }

    /**
     * Commit 5c (spec §5.3): draw the restored pellet overlay for Sub-Phase B.
     * Same warm yellow dots as {@link #drawPellets}, placed at the centers of
     * the floor tiles in {@code restored}. The maze itself carries no pellet
     * overlay in this phase — this set is the single source of truth.
     *
     * @param g        target graphics context
     * @param restored set of floor tiles already carrying a restored pellet
     * @param originX  pixel x of the maze's top-left tile (0,0)
     * @param originY  pixel y of the maze's top-left tile (0,0)
     */
    public void drawRestoredPellets(Graphics2D g, Collection<Point> restored,
                                     int originX, int originY) {
        int tile = Maze.TILE;
        g.setColor(new Color(0xffffcc)); // warm white/yellow pellet
        int r = 3; // ~3px radius dot
        int d = 2 * r;
        for (Point p : restored) {
            int cx = originX + p.col * tile + tile / 2;
            int cy = originY + p.row * tile + tile / 2;
            g.fillOval(cx - r, cy - r, d, d);
        }
    }

    /**
     * Draw the statistics corner in the upper-left (spec §6.1 / §7.3).
     * <p>
     * Each visible counter on its own line:
     * <pre>
     *   Pellets: n
     *   Fear: n
     *   Guilt: n   (only when hud.showGuilt is true, drawn in red)
     * </pre>
     *
     * @param g   target graphics context
     * @param hud the current HUD model
     */
    public void drawHud(Graphics2D g, HudModel hud) {
        g.setFont(FontLoader.hud());
        g.setColor(Color.WHITE);

        int y = HUD_TOP;
        g.drawString("Pellets: " + hud.pellets, HUD_LEFT, y);
        y += HUD_LINE_H;
        g.drawString("Fear: " + hud.fear, HUD_LEFT, y);
        if (hud.showGuilt) {
            y += HUD_LINE_H;
            g.setColor(new Color(0xff4444));
            g.drawString("Guilt: " + hud.guilt, HUD_LEFT, y);
        }
    }

    /** Right margin for the objective corner (a touch more breathing room than the 12px left stats margin). */
    private static final int OBJECTIVE_RIGHT_MARGIN = 16;

    /**
     * Draw the current objective text in the upper-right corner, right-aligned
     * (spec §6.3 / §7.3). Mirrors the statistics corner (upper-left).
     *
     * @param g             target graphics context
     * @param objective     text to display (null/empty draws nothing)
     * @param windowRightX  right edge of the window in panel pixels
     * @param topY          baseline y for the objective line (upper band)
     */
    public void drawObjective(Graphics2D g, String objective, int windowRightX, int topY) {
        if (objective == null || objective.isEmpty()) return;
        g.setFont(FontLoader.objective());
        g.setColor(new Color(0x66ffff)); // cyan, readable on dark bg
        int w = g.getFontMetrics().stringWidth(objective);
        g.drawString(objective, windowRightX - OBJECTIVE_RIGHT_MARGIN - w, topY);
    }

    /**
     * Commit 3d: draw all ghosts (spec §3.2, §7.4).
     * <p>
     * Each ghost is a classic dome with a wavy skirt that bobs by
     * {@code phase = (int)(elapsed * 6 + ghost.id()) % 2}.
     *
     * @param g        target graphics context
     * @param ghosts   list of ghosts to render
     * @param originX  pixel x of the maze's top-left tile (0,0)
     * @param originY  pixel y of the maze's top-left tile (0,0)
     * @param elapsed  total elapsed seconds (drives bobbing animation)
     */
    public void drawGhosts(Graphics2D g, List<Ghost> ghosts, int originX, int originY, double elapsed) {
        int tile = Maze.TILE;
        for (Ghost ghost : ghosts) {
            if (!ghost.alive()) continue;
            double cx = ghost.pixelX(originX);
            double cy = ghost.pixelY(originY);
            int size = ghost.small() ? tile - 10 : tile - 4;
            int bob = (int)(elapsed * 6 + ghost.id()) % 2;
            // Bob offset: 2px up on odd frames
            double bobOffset = (bob == 1) ? -2.0 : 0.0;
            drawGhost(g, cx, cy + bobOffset, size, ghost.color());
        }
    }

    /**
     * Draw a single ghost: classic dome body + wavy skirt + two eyes.
     *
     * @param g     target graphics context
     * @param cx    pixel x-center
     * @param cy    pixel y-center
     * @param size  total height in pixels
     * @param color ghost body color
     */
    private void drawGhost(Graphics2D g, double cx, double cy, int size, Color color) {
        int r = size / 2;
        int x = (int)(cx - r);
        int y = (int)(cy - r);

        // Body: dome (top half) + rectangular sides
        g.setColor(color);
        // Dome: upper half-circle
        g.fillArc(x, y, size, size, 0, 180);
        // Sides: rectangle from mid-height down
        int sideTop = y + r;
        int sideH = r - 4; // leave room for skirt
        g.fillRect(x, sideTop, size, sideH);

        // Wavy skirt: 3 bumps at the bottom
        int skirtY = y + size - 4;
        int bumpW = size / 3;
        for (int i = 0; i < 3; i++) {
            int bx = x + i * bumpW;
            g.fillArc(bx, skirtY - bumpW / 2, bumpW, bumpW, 180, 180);
        }

        // Eyes: two white circles with dark pupils, centered in upper half
        int eyeR = Math.max(3, size / 8);
        int eyeY = y + r / 2;
        int eyeOffset = size / 5;
        // Left eye
        g.setColor(Color.WHITE);
        g.fillOval((int)(cx - eyeOffset - eyeR), eyeY - eyeR, eyeR * 2, eyeR * 2);
        // Right eye
        g.fillOval((int)(cx + eyeOffset - eyeR), eyeY - eyeR, eyeR * 2, eyeR * 2);
        // Pupils
        g.setColor(Color.BLACK);
        int pupilR = Math.max(2, eyeR / 2);
        g.fillOval((int)(cx - eyeOffset - pupilR), eyeY - pupilR, pupilR * 2, pupilR * 2);
        g.fillOval((int)(cx + eyeOffset - pupilR), eyeY - pupilR, pupilR * 2, pupilR * 2);
    }

    /**
     * Commit 3b: draw Pac-Man as a pie wedge whose mouth open-angle
     * oscillates over 4 frames (spec §3.2 / §7.4).
     * <p>
     * The mouth direction is determined by {@code facing}. When {@code facing}
     * is {@code null} (stopped/idle), the mouth defaults to facing right.
     *
     * @param g         target graphics context
     * @param cx        pixel x-center of Pac-Man
     * @param cy        pixel y-center of Pac-Man
     * @param size      diameter of the circle in pixels
     * @param color     fill color (yellow in Stage 1, red in Stage 2+)
     * @param animFrame mouth animation frame (0-3); 0 = wide open, 3 = closed
     * @param facing    current movement direction (null = idle, mouth faces right)
     */
    public void drawPacMan(Graphics2D g, double cx, double cy, int size, Color color,
                           int animFrame, Direction facing) {
        g.setColor(color);
        int r = size / 2;
        int x = (int)(cx - r);
        int y = (int)(cy - r);

        // Mouth opening per frame: wide open → closing → nearly closed → closed
        double[] mouthAngles = {50.0, 30.0, 10.0, 0.0};
        double mouthAngle = mouthAngles[animFrame % 4];

        if (mouthAngle <= 0.0) {
            // Fully closed: draw a solid circle
            g.fillOval(x, y, size, size);
            return;
        }

        // Mouth center angle in Java coordinates (0° = right, 90° = up, etc.)
        double mouthCenter;
        if (facing == null) {
            mouthCenter = 0; // idle: face right
        } else {
            switch (facing) {
                case RIGHT: mouthCenter = 0;   break;
                case UP:    mouthCenter = 90;  break;
                case LEFT:  mouthCenter = 180; break;
                case DOWN:  mouthCenter = 270; break;
                default:    mouthCenter = 0;
            }
        }

        // The body is a pie arc starting just after the mouth gap and sweeping
        // counterclockwise around the remainder.
        double halfMouth = mouthAngle / 2.0;
        int startAngle = (int)(mouthCenter + halfMouth);
        int extent = (int)(360.0 - mouthAngle);
        g.fillArc(x, y, size, size, startAngle, extent);
    }

    /** Monster body color (spec §5.1: "huge ... green ... monster"). */
    private static final Color MONSTER_COLOR = new Color(0x33cc33);

    /** Monster eye color (spec §5.1: "red eyes"). */
    private static final Color MONSTER_EYE = new Color(0xff2222);

    /**
     * Commit 5a: draw the Final-Sequence monster — a huge, stationary,
     * green Pac-Man-like creature with red eyes and a wide-open screaming
     * mouth (spec §5.1). Purely decorative: never moves, chases, or
     * collides. Drawn into the dark upper third above the maze.
     *
     * @param g    target graphics context
     * @param cx   pixel x-center of the monster
     * @param cy   pixel y-center of the monster (in the upper third)
     * @param size diameter of the monster body in pixels
     */
    public void drawMonster(Graphics2D g, double cx, double cy, int size) {
        int r = size / 2;
        int x = (int)(cx - r);
        int y = (int)(cy - r);

        // Screaming mouth: a very wide gap opening toward the bottom,
        // i.e. toward the player. AWT fillArc convention: 0° = 3:00 right,
        // 90° = 12:00 up, 180° = 9:00 left, 270° = 6:00 down (matches the
        // direction mapping in drawPacMan: DOWN -> 270). Carving the gap
        // out of a full circle leaves the body as a wide-open pie.
        double mouthCenter = 270.0;  // open downward, toward the player
        double mouthAngle = 150.0;   // wide "scream"
        double halfMouth = mouthAngle / 2.0;
        int startAngle = (int)(mouthCenter + halfMouth);
        int extent = (int)(360.0 - mouthAngle);
        g.setColor(MONSTER_COLOR);
        g.fillArc(x, y, size, size, startAngle, extent);

        // Red eyes: two menacing ovals in the upper portion of the face.
        int eyeR = Math.max(6, size / 12);
        int eyeOffset = size / 5;
        int eyeY = (int)(cy - size / 5);
        g.setColor(MONSTER_EYE);
        g.fillOval((int)(cx - eyeOffset - eyeR), eyeY - eyeR, eyeR * 2, eyeR * 2);
        g.fillOval((int)(cx + eyeOffset - eyeR), eyeY - eyeR, eyeR * 2, eyeR * 2);
        // Dark pupils to make the eyes read as "angry".
        int pupilR = Math.max(2, eyeR / 3);
        g.setColor(Color.BLACK);
        g.fillOval((int)(cx - eyeOffset - pupilR), eyeY - pupilR, pupilR * 2, pupilR * 2);
        g.fillOval((int)(cx + eyeOffset - pupilR), eyeY - pupilR, pupilR * 2, pupilR * 2);
    }

    // ── Commit 5b: Sub-Phase A safe square + flash (spec §5.2, §7.4) ─────

    /** Green outline color for the safe square (spec §5.2 / §7.4). */
    private static final Color SAFE_SQUARE = new Color(0x33ff33);

    /**
     * Commit 5b: draw the green-outlined safe square on its tile
     * (spec §5.2 — "a green-outlined safe square appears at a random
     * floor tile"; §7.4 — "must be visually distinct and clear").
     *
     * @param g        target graphics context
     * @param col      safe tile column (maze coordinates)
     * @param row      safe tile row
     * @param originX  pixel x of the maze's top-left tile
     * @param originY  pixel y of the maze's top-left tile
     */
    public void drawSafeSquare(Graphics2D g, int col, int row, int originX, int originY) {
        int tile = Maze.TILE;
        int inset = 3;
        int x = originX + col * tile + inset;
        int y = originY + row * tile + inset;
        int s = tile - 2 * inset;
        g.setColor(SAFE_SQUARE);
        g.setStroke(new BasicStroke(3f));
        g.drawRect(x, y, s, s);
        g.setStroke(new BasicStroke(1f));
    }

    /**
     * Commit 5b: draw the white flash overlay covering the whole maze
     * area <em>except</em> the safe-square tile, which stays dark and is
     * re-outlined in green (spec §5.2 / §18 "Flash effect").
     *
     * @param g        target graphics context
     * @param mazeW    maze pixel width
     * @param mazeH    maze pixel height
     * @param originX  pixel x of the maze's top-left tile
     * @param originY  pixel y of the maze's top-left tile
     * @param safeCol  safe tile column (spared by the flash)
     * @param safeRow  safe tile row
     */
    public void drawFlash(Graphics2D g, int mazeW, int mazeH,
                          int originX, int originY, int safeCol, int safeRow) {
        int tile = Maze.TILE;
        // White over the entire maze area (spec §7.4: "fills the entire
        // maze area (screen) except the safe square").
        g.setColor(Color.WHITE);
        g.fillRect(originX, originY, mazeW, mazeH);
        // Sparing: repaint the safe tile with the panel background so it
        // reads as "unflashed/dark" (spec §5.2).
        g.setColor(new Color(0x0a0a1a));
        g.fillRect(originX + safeCol * tile, originY + safeRow * tile, tile, tile);
        // Re-draw the green outline so the safe tile is unmistakable.
        drawSafeSquare(g, safeCol, safeRow, originX, originY);
    }
}
