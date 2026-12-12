package ui;

import game.HudModel;
import game.Maze;

import java.awt.Color;
import java.awt.Graphics2D;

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
     * Commit 2d: draw the debug Pac-Man placeholder — a solid yellow square
     * occupying tile ({@code col},{@code row}), with a small inset so tile
     * boundaries remain visible. Removed in commit 3a.
     *
     * @param g        target graphics context
     * @param col      tile column of the square (0-indexed)
     * @param row      tile row of the square (0-indexed)
     * @param originX  pixel x of the maze's top-left tile (0,0)
     * @param originY  pixel y of the maze's top-left tile (0,0)
     */
    public void drawDebugPacman(Graphics2D g, int col, int row, int originX, int originY) {
        int tile = Maze.TILE;
        int inset = 3;
        g.setColor(Color.YELLOW);
        g.fillRect(originX + col * tile + inset,
                   originY + row * tile + inset,
                   tile - 2 * inset,
                   tile - 2 * inset);
    }
}
