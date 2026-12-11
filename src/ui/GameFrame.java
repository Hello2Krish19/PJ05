package ui;

import javax.swing.JFrame;
import java.awt.Color;

public class GameFrame extends JFrame {

    private static final Color BG = new Color(0x0a0a1a);

    public GameFrame() {
        super("Pac-Man: Revenge");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 700);
        setResizable(false);
        getContentPane().setBackground(BG);

        GamePanel panel = new GamePanel();
        add(panel);
    }
}
