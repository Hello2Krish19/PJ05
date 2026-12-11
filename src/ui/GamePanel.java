package ui;

import game.Direction;
import game.GameLogic;
import game.GameState;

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
    private long lastNanos = System.nanoTime();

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
            case DEATH:
                drawDeath(g2);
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

    /** Win screen (spec §9.3). */
    private void drawWin(Graphics2D g2) {
        g2.setFont(FontLoader.title());
        g2.setColor(new Color(0x88ff88));
        drawCentered(g2, "REVENGE COMPLETE", H / 3 + 40);

        g2.setFont(FontLoader.hud());
        g2.setColor(Color.WHITE);
        drawCentered(g2, "You thought your guilt would save you.", H / 3 + 100);

        g2.setFont(FontLoader.title());
        g2.setColor(new Color(0xff4444));
        drawCentered(g2, "Guilt: 500", H / 3 + 160);

        double elapsed = gameLogic.elapsed();
        if ((elapsed * 2) % 1 < 0.5) {
            g2.setFont(FontLoader.hud());
            g2.setColor(new Color(0x88ff88));
            drawCentered(g2, "Press R to play again", H / 3 + 220);
        }
    }

    public GameLogic gameLogic() {
        return gameLogic;
    }
}
