package ui;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/**
 * Loads a retro pixel font ("Press Start 2P") if available on the system or
 * bundled as a resource, otherwise falls back to bold Monospaced (spec §7.2).
 */
public final class FontLoader {

    private static final String FONT_RESOURCE = "/fonts/PressStart2P.ttf";
    private static final String FONT_FILE = "PressStart2P.ttf";
    private static Font base;

    private FontLoader() {}

    /** Resolves the pixel font once; returns the cached base font. */
    public static synchronized Font loadPixelFont() {
        if (base != null) return base;

        Font f = null;

        // 1. Try bundled resource.
        try (InputStream in = FontLoader.class.getResourceAsStream(FONT_RESOURCE)) {
            if (in != null) {
                f = Font.createFont(Font.TRUETYPE_FONT, in);
            }
        } catch (IOException | FontFormatException | RuntimeException e) {
            f = null;
        }

        // 2. Try a file next to the project root (src/ or parent).
        if (f == null) {
            for (String dir : new String[]{".", "..", "fonts"}) {
                File file = new File(dir, FONT_FILE);
                if (file.exists()) {
                    try {
                        f = Font.createFont(Font.TRUETYPE_FONT, file);
                        break;
                    } catch (IOException | FontFormatException | RuntimeException e) {
                        // try next candidate
                    }
                }
            }
        }

        // 3. Fall back to bold monospaced (spec §7.2).
        if (f == null) {
            f = new Font(Font.MONOSPACED, Font.BOLD, 16);
        } else {
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
        }

        base = f;
        return base;
    }

    /** Large title font (title screen, big headings). */
    public static Font title() {
        return loadPixelFont().deriveFont(Font.BOLD, 32f);
    }

    /** Standard HUD font (stat counters). */
    public static Font hud() {
        return loadPixelFont().deriveFont(Font.BOLD, 16f);
    }

    /** Smaller font for the objective line (upper-right corner). */
    public static Font objective() {
        return loadPixelFont().deriveFont(Font.BOLD, 12f);
    }

    /** Verification helper: prints the resolved font family name. */
    public static void main(String[] args) {
        System.out.println("Resolved font: " + loadPixelFont().getFamily());
    }
}
