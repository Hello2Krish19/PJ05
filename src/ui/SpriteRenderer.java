package ui;

import game.Direction;
import game.HudModel;
import game.Maze;
import game.ghosts.Ghost;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.BasicStroke;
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

    /**
     * Draw the current objective text beneath the maze, right-aligned
     * (spec §6.3 / §7.3).
     *
     * @param g           target graphics context
     * @param objective   text to display (null/empty draws nothing)
     * @param mazeRightX  right edge of the maze in panel pixels
     * @param belowMazeY  y coordinate of the maze bottom edge
     */
    public void drawObjective(Graphics2D g, String objective, int mazeRightX, int belowMazeY) {
        if (objective == null || objective.isEmpty()) return;
        g.setFont(FontLoader.objective());
        g.setColor(new Color(0xaaaaaa));
        int w = g.getFontMetrics().stringWidth(objective);
        g.drawString(objective, mazeRightX - w, belowMazeY + 20);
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
}
