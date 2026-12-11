package ui;

import game.Direction;
import game.GameLogic;
import game.GameState;

import javax.swing.JPanel;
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

    private final GameLogic gameLogic = new GameLogic();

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

        // Placeholder per-state text (real screens land in commits 1d/1e).
        g2.setFont(FontLoader.hud());
        g2.setColor(Color.WHITE);
        String label = "State: " + gameLogic.state();
        int tw = g2.getFontMetrics().stringWidth(label);
        g2.drawString(label, (W - tw) / 2, H / 2);
    }

    public GameLogic gameLogic() {
        return gameLogic;
    }
}
