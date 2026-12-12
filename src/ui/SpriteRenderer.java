package ui;

import game.Maze;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * All sprite/maze drawing (spec §11.1 Rendering layer).
 * <p>
 * Kept free of game-state knowledge: methods receive the data they need
 * (a {@link Maze}, an origin, etc.) so the same renderer serves every phase.
 * Pure Swing — never imported from {@code game/}.
 */
public class SpriteRenderer {

    /** Classic dark-toned wall blue (spec §3.2 / §7.4 "readable walls"). */
    private static final Color WALL_COLOR = new Color(0x3355ff);

    /** Small inset so adjacent wall tiles read as connected blocks. */
    private static final int WALL_INSET = 0;

    /** Corner radius for wall tiles (rounded rectangles per commit 2b). */
    private static final int WALL_ARC = 10;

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
}
