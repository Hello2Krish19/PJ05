package ui;

import game.Direction;
import game.GameLogic;
import game.GameState;
import game.Maze;
import game.pacman.PacMan;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;

public class GamePanel extends JPanel {

    private static final Color BG = new Color(0x0a0a1a);
    private static final int W = 800;
    private static final int H = 700;
    private static final int TICK_MS = 16; // ~60 FPS (spec §11.4)

    private final GameLogic gameLogic = new GameLogic();
    private final SpriteRenderer renderer = new SpriteRenderer();
    private long lastNanos = System.nanoTime();

    // Maze pixel size is fixed by the 17×13 grid (commit 2a) — computed here so
    // the origin is a stable class constant (spec §7.3).
    private static final int MAZE_PX_W = 17 * Maze.TILE;
    private static final int MAZE_PX_H = 13 * Maze.TILE;

    /**
     * Maze origin (commit 2b, spec §7.3): horizontally centered, placed in the
     * lower half with a tall empty upper third reserved for the monster.
     */
    private static final int MAZE_ORIGIN_X = (W - MAZE_PX_W) / 2;
    private static final int MAZE_ORIGIN_Y = H - MAZE_PX_H - 70;

    public GamePanel() {
        setPreferredSize(new Dimension(W, H));
        setBackground(BG);
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKey(e);
            }
        });
        javax.swing.SwingUtilities.invokeLater(this::requestFocusInWindow);

        // Game-loop timer: tick logic, then repaint (spec §11.4).
        Timer timer = new Timer(TICK_MS, e -> {
            long now = System.nanoTime();
            double dt = (now - lastNanos) / 1_000_000_000.0;
            lastNanos = now;
            gameLogic.tick(dt);
            repaint();
        });
        timer.setCoalesce(true);
        timer.start();
    }

    private void handleKey(KeyEvent e) {
        int code = e.getKeyCode();

        // R restarts from any state (spec §18).
        if (code == KeyEvent.VK_R) {
            gameLogic.handleRestart();
            repaint();
            return;
        }

        // N = debug skip to next state (workaround for testing the
        // final sequence before its commits land).
        if (code == KeyEvent.VK_N) {
            gameLogic.handleSkipNext();
            repaint();
            return;
        }

        // F = cheat: toggle Pac-Man's 2× super speed (not in spec).
        if (code == KeyEvent.VK_F) {
            gameLogic.handleSuperSpeedToggle();
            repaint();
            return;
        }

        // I = cheat: toggle Pac-Man invulnerability (not in spec).
        if (code == KeyEvent.VK_I) {
            gameLogic.handleInvulnerabilityToggle();
            repaint();
            return;
        }

        if (gameLogic.state() == GameState.TITLE) {
            // Any key starts the game (spec §10).
            gameLogic.handleStart();
        } else {
            Direction dir = toDirection(code);
            if (dir != null) {
                gameLogic.handleDirection(dir);
            }
        }
        requestFocusInWindow();
        repaint();
    }

    private static Direction toDirection(int code) {
        switch (code) {
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:   return Direction.UP;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:   return Direction.DOWN;
            case KeyEvent.VK_LEFT:
            case KeyEvent.VK_A:   return Direction.LEFT;
            case KeyEvent.VK_RIGHT:
            case KeyEvent.VK_D:   return Direction.RIGHT;
            default:              return null;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        switch (gameLogic.state()) {
            case TITLE:
                drawTitle(g2);
                break;
            case STAGE1:
                // Commit 2b: render the maze, centered and low (spec §7.3).
                renderer.drawMaze(g2, gameLogic.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                // Commit 3c: render pellets (spec §3.2).
                renderer.drawPellets(g2, gameLogic.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                // Commit 3d: render ghosts with bobbing (spec §3.2 / §7.4).
                renderer.drawGhosts(g2, gameLogic.ghosts().ghosts(),
                        MAZE_ORIGIN_X, MAZE_ORIGIN_Y, gameLogic.elapsed());
                // Commit 2c: HUD upper-left, objective upper-right (spec §6.3).
                // Anchor to the panel's actual width (frame insets shrink it below W).
                renderer.drawHud(g2, gameLogic.hud());
                renderer.drawObjective(g2, gameLogic.hud().objective, getWidth(), 14);
                // Commit 3b: smooth Pac-Man with animated mouth (spec §3.2 / §7.4).
                PacMan pm = gameLogic.pacMan();
                double px = pm.pixelX(MAZE_ORIGIN_X);
                double py = pm.pixelY(MAZE_ORIGIN_Y);
                renderer.drawPacMan(g2, px, py, Maze.TILE - 4, pm.color(),
                        pm.animFrame(), pm.facing());
                break;
            case STAGE2:
                // Commit 4b: Stage 2 render — same as STAGE1 minus pellets (all collected).
                renderer.drawMaze(g2, gameLogic.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                // 9 idle ghosts (commit 4b); small ghosts render at tile-10 (spec §4.3).
                renderer.drawGhosts(g2, gameLogic.ghosts().ghosts(),
                        MAZE_ORIGIN_X, MAZE_ORIGIN_Y, gameLogic.elapsed());
                renderer.drawHud(g2, gameLogic.hud());
                renderer.drawObjective(g2, gameLogic.hud().objective, getWidth(), 14);
                PacMan pm2 = gameLogic.pacMan();
                double px2 = pm2.pixelX(MAZE_ORIGIN_X);
                double py2 = pm2.pixelY(MAZE_ORIGIN_Y);
                renderer.drawPacMan(g2, px2, py2, Maze.TILE - 4, pm2.color(),
                        pm2.animFrame(), pm2.facing());
                break;
            case MONSTER_REVEAL:
                // Commit 5a: Final Sequence render — same maze (spec §5.1),
                // plus the huge stationary green monster in the dark upper
                // third. No ghosts; purely decorative, never collides.
                renderer.drawMaze(g2, gameLogic.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                // Monster centered in the upper third (y < MAZE_ORIGIN_Y=292).
                renderer.drawMonster(g2, W / 2.0, 150, 200);
                renderer.drawHud(g2, gameLogic.hud());
                renderer.drawObjective(g2, gameLogic.hud().objective, getWidth(), 14);
                PacMan pmf = gameLogic.pacMan();
                double pxf = pmf.pixelX(MAZE_ORIGIN_X);
                double pyf = pmf.pixelY(MAZE_ORIGIN_Y);
                renderer.drawPacMan(g2, pxf, pyf, Maze.TILE - 4, pmf.color(),
                        pmf.animFrame(), pmf.facing());
                break;
            case SUB_PHASE_B:
                // Commit 5c: Sub-Phase B — pellet restoration (spec §5.3).
                // Same maze + monster as the rest of the Final Sequence,
                // plus the progressively re-lit pellet overlay: a dot
                // appears on each floor tile Pac-Man first walks across.
                renderer.drawMaze(g2, gameLogic.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                renderer.drawMonster(g2, W / 2.0, 150, 200);
                renderer.drawRestoredPellets(g2, gameLogic.restoredPellets(),
                        MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                renderer.drawHud(g2, gameLogic.hud());
                renderer.drawObjective(g2, gameLogic.hud().objective, getWidth(), 14);
                PacMan pmb = gameLogic.pacMan();
                double pxb = pmb.pixelX(MAZE_ORIGIN_X);
                double pyb = pmb.pixelY(MAZE_ORIGIN_Y);
                renderer.drawPacMan(g2, pxb, pyb, Maze.TILE - 4, pmb.color(),
                        pmb.animFrame(), pmb.facing());
                break;
            case SUB_PHASE_A:
                // Commit 5b: Sub-Phase A — safe-square survival (spec §5.2).
                // Same maze + monster as the rest of the Final Sequence,
                // plus the green-outlined safe square and (briefly) the
                // white flash that spares the safe tile.
                renderer.drawMaze(g2, gameLogic.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                renderer.drawMonster(g2, W / 2.0, 150, 200);
                game.FinalSequence fs = gameLogic.finalSeq();
                if (fs.safeSquare() != null) {
                    // Green-outlined safe square (spec §5.2 / §7.4).
                    renderer.drawSafeSquare(g2, fs.safeSquare().col, fs.safeSquare().row,
                            MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                    // White flash covering the maze except the safe tile
                    // (spec §5.2 / §18), for ~1 s at each round's end.
                    if (fs.isFlashing()) {
                        renderer.drawFlash(g2, MAZE_PX_W, MAZE_PX_H,
                                MAZE_ORIGIN_X, MAZE_ORIGIN_Y,
                                fs.safeSquare().col, fs.safeSquare().row);
                    }
                }
                renderer.drawHud(g2, gameLogic.hud());
                renderer.drawObjective(g2, gameLogic.hud().objective, getWidth(), 14);
                PacMan pma = gameLogic.pacMan();
                double pxa = pma.pixelX(MAZE_ORIGIN_X);
                double pya = pma.pixelY(MAZE_ORIGIN_Y);
                renderer.drawPacMan(g2, pxa, pya, Maze.TILE - 4, pma.color(),
                        pma.animFrame(), pma.facing());
                break;
            case DEATH:
                drawDeath(g2);
                break;
            case SUB_PHASE_C:
                // Commit 5d: Sub-Phase C — 10 s guilt countdown (spec §5.4).
                // Same maze + monster as the rest of the Final Sequence; the
                // Guilt counter is now visible in the statistics corner.
                renderer.drawMaze(g2, gameLogic.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
                renderer.drawMonster(g2, W / 2.0, 150, 200);
                renderer.drawHud(g2, gameLogic.hud());
                renderer.drawObjective(g2, gameLogic.hud().objective, getWidth(), 14);
                PacMan pmc = gameLogic.pacMan();
                double pxc = pmc.pixelX(MAZE_ORIGIN_X);
                double pyc = pmc.pixelY(MAZE_ORIGIN_Y);
                renderer.drawPacMan(g2, pxc, pyc, Maze.TILE - 4, pmc.color(),
                        pmc.animFrame(), pmc.facing());
                break;
            case ENDING:
                // Commit 5d: the ending reveal (spec §5.4 steps 1–5).
                drawEnding(g2);
                break;
            case WIN:
                drawWin(g2);
                break;
            default:
                // Placeholder for other play states (real content in later phases).
                g2.setFont(FontLoader.hud());
                g2.setColor(Color.WHITE);
                String label = "State: " + gameLogic.state();
                int tw = g2.getFontMetrics().stringWidth(label);
                g2.drawString(label, (W - tw) / 2, H / 2);
                break;
        }
    }

    /** Title screen (spec §9.1). */
    private void drawTitle(Graphics2D g2) {
        double elapsed = gameLogic.elapsed();

        // Big title, centered in the upper third.
        g2.setFont(FontLoader.title());
        g2.setColor(Color.YELLOW);
        String title = "PAC-MAN: REVENGE";
        int tw = g2.getFontMetrics().stringWidth(title);
        g2.drawString(title, (W - tw) / 2, H / 3);

        // Instructions block.
        g2.setFont(FontLoader.hud());
        g2.setColor(Color.WHITE);
        int y = H / 3 + 60;
        drawCentered(g2, "Move: Arrow Keys / WASD", y);
        drawCentered(g2, "Collect pellets. Survive the ghosts.", y += 30);
        drawCentered(g2, "Then make them pay.", y += 30);

        // Blinking start prompt: on for the first half of each 0.5s cycle.
        if ((elapsed * 2) % 1 < 0.5) {
            g2.setColor(new Color(0x88ff88));
            drawCentered(g2, "Press ENTER to start", y += 60);
        }
    }

    private static void drawCentered(Graphics2D g2, String s, int y) {
        int w = g2.getFontMetrics().stringWidth(s);
        g2.drawString(s, (W - w) / 2, y);
    }

    /** Death screen (spec §9.2). */
    private void drawDeath(Graphics2D g2) {
        g2.setFont(FontLoader.title());
        g2.setColor(new Color(0xff4444));
        drawCentered(g2, "CAUGHT", H / 3 + 40);

        g2.setFont(FontLoader.hud());
        g2.setColor(Color.WHITE);
        drawCentered(g2, "The maze claims another soul.", H / 3 + 100);

        double elapsed = gameLogic.elapsed();
        if ((elapsed * 2) % 1 < 0.5) {
            g2.setColor(new Color(0x88ff88));
            drawCentered(g2, "Press R to restart", H / 3 + 180);
        }
    }

    /**
     * Commit 5d (spec §5.4): the ending reveal. White flash → the nine
     * grey ghosts at the Stage 2 spawn row with the guilt value prominent →
     * fade to black. Timing lives in {@code GameLogic.tickEnding}.
     */
    private void drawEnding(Graphics2D g2) {
        double t = gameLogic.elapsed() - gameLogic.endingStart();

        // Steps 1–2: scene (maze, monster, guilt HUD, the grey ghosts).
        renderer.drawMaze(g2, gameLogic.maze(), MAZE_ORIGIN_X, MAZE_ORIGIN_Y);
        renderer.drawMonster(g2, W / 2.0, 150, 200);
        renderer.drawHud(g2, gameLogic.hud());
        renderer.drawObjective(g2, gameLogic.hud().objective, getWidth(), 14);
        renderer.drawGhosts(g2, gameLogic.ghosts().ghosts(),
                MAZE_ORIGIN_X, MAZE_ORIGIN_Y, gameLogic.elapsed());

        // Step 1: full white flash for the first second.
        if (t < 1.0) {
            g2.setColor(Color.WHITE);
            g2.fillRect(0, 0, W, H);
        }

        // Step 3: guilt value prominently, large red, over the scene.
        g2.setFont(FontLoader.title());
        g2.setColor(new Color(0xff4444));
        drawCentered(g2, "GUILT: " + gameLogic.hud().guilt, H / 2 - 40);

        // Step 4: fade to black over the final half second.
        if (t > 2.0) {
            double alpha = Math.min(1.0, (t - 2.0) / 0.5);
            g2.setColor(new Color(0, 0, 0, (int) (alpha * 255)));
            g2.fillRect(0, 0, W, H);
        }
    }

    /** Win screen (spec §9.3). */
    private void drawWin(Graphics2D g2) {
        g2.setFont(FontLoader.title());
        g2.setColor(new Color(0x88ff88));
        drawCentered(g2, "REVENGE COMPLETE", H / 3 + 40);

        g2.setFont(FontLoader.hud());
        g2.setColor(Color.WHITE);
        drawCentered(g2, "You thought your guilt would save you.", H / 3 + 100);

        // Real HUD values: guilt (500 at the 10 s end, spec §15.1) + pellets.
        g2.setFont(FontLoader.title());
        g2.setColor(new Color(0xff4444));
        drawCentered(g2, "Guilt: " + gameLogic.hud().guilt, H / 3 + 160);
        g2.setFont(FontLoader.hud());
        g2.setColor(Color.WHITE);
        drawCentered(g2, "Pellets: " + gameLogic.hud().pellets, H / 3 + 200);

        double elapsed = gameLogic.elapsed();
        if ((elapsed * 2) % 1 < 0.5) {
            g2.setFont(FontLoader.hud());
            g2.setColor(new Color(0x88ff88));
            drawCentered(g2, "Press R to play again", H / 3 + 260);
        }
    }

    public GameLogic gameLogic() {
        return gameLogic;
    }
}
