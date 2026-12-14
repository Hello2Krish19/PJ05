package tests;

import game.GameLogic;
import game.Maze;
import game.pacman.PacMan;
import ui.SpriteRenderer;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Headless render probe for commit 5a (Monster Reveal, spec §5.1).
 * <p>
 * Mirrors the exact draw calls GamePanel makes in the MONSTER_REVEAL/SUB_PHASE
 * branch, renders into an off-screen image, then samples pixels to prove the
 * monster paints green in the dark upper third (y < MAZE_ORIGIN_Y) and that
 * the maze still renders below it.
 */
public class MonsterRenderProbe {

    // Same layout constants as GamePanel.
    static final int W = 800, H = 700;
    static final int MAZE_ORIGIN_X = (W - 17 * Maze.TILE) / 2; // 179
    static final int MAZE_ORIGIN_Y = H - 13 * Maze.TILE - 70;  // 292

    static int pass = 0, fail = 0;

    static void check(String label, boolean cond) {
        if (cond) { pass++; System.out.println("  PASS: " + label); }
        else { fail++; System.out.println("  FAIL: " + label); }
    }

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");

        // Drive the real logic to MONSTER_REVEAL so maze/hud/pac are in the
        // exact state the panel would render.
        GameLogic gl = new GameLogic();
        gl.handleStart();       // TITLE -> STAGE1
        gl.handleSkipNext();    // STAGE1 -> STAGE2
        gl.handleSkipNext();    // STAGE2 -> MONSTER_REVEAL

        SpriteRenderer r = new SpriteRenderer();
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();

        // Background (panel BG).
        g2.setColor(new Color(0x0a0a1a));
        g2.fillRect(0, 0, W, H);

        // The exact Final-Sequence draw calls from GamePanel.
        r.drawMaze(g2, gl.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
        r.drawMonster(g2, W / 2.0, 150, 200);
        PacMan pm = gl.pacMan();
        r.drawPacMan(g2, pm.pixelX(MAZE_ORIGIN_X), pm.pixelY(MAZE_ORIGIN_Y),
                Maze.TILE - 4, pm.color(), pm.animFrame(), pm.facing());

        g2.dispose();

        // 1. Monster green present in the upper third (centered region).
        int upperGreen = 0;
        for (int y = 0; y < MAZE_ORIGIN_Y; y += 3) {
            for (int x = 0; x < W; x += 3) {
                Color c = new Color(img.getRGB(x, y));
                if (c.getRed() < 120 && c.getGreen() > 120 && c.getBlue() < 120)
                    upperGreen++;
            }
        }
        check("monster green pixels in upper third (y<292): " + upperGreen,
                upperGreen > 50);

        // 2. Monster body near its center (400,150) is green.
        Color center = new Color(img.getRGB(400, 150));
        check("monster center (400,150) is green, got " + center,
                center.getGreen() > 120 && center.getRed() < 120);

        // 3. A red eye pixel exists in the upper third.
        int redEyes = 0;
        for (int y = 60; y < 220; y += 2) {
            for (int x = 300; x < 500; x += 2) {
                Color c = new Color(img.getRGB(x, y));
                if (c.getRed() > 180 && c.getGreen() < 90 && c.getBlue() < 90)
                    redEyes++;
            }
        }
        check("monster red eye pixels in upper third: " + redEyes, redEyes > 20);

        // 4. Screaming mouth: the very bottom of the monster's bounding circle
        //    (400, ~250) should NOT be monster-green — that's the open gap.
        Color mouthGap = new Color(img.getRGB(400, 245));
        check("mouth gap at (400,245) is not monster-green, got " + mouthGap,
                !(mouthGap.getGreen() > 120 && mouthGap.getRed() < 120));

        // 5. Maze still renders below the upper third (blue wall pixels).
        int wallBlue = 0;
        for (int y = MAZE_ORIGIN_Y; y < H - 70; y += 3) {
            for (int x = 0; x < W; x += 3) {
                Color c = new Color(img.getRGB(x, y));
                if (c.getBlue() > 200 && c.getRed() < 90 && c.getGreen() < 120)
                    wallBlue++;
            }
        }
        check("maze wall-blue pixels below upper third: " + wallBlue, wallBlue > 100);

        // 6. State really is MONSTER_REVEAL (logic side is consistent).
        check("logic state == MONSTER_REVEAL",
                gl.state() == game.GameState.MONSTER_REVEAL);

        System.out.println();
        System.out.println("MonsterRenderProbe: " + pass + " passed, " + fail + " failed.");
        if (fail > 0) System.exit(1);
    }
}
