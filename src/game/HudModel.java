package game;

/**
 * HUD statistics model (spec §6). Pure data — no Swing dependency.
 * <p>
 * Fields are updated by {@link GameLogic} each tick and read by the
 * {@code ui/SpriteRenderer} for display.
 */
public class HudModel {

    /** Pellets collected in Stage 1 / restored in Sub-Phase B. */
    public int pellets;

    /** Fear value (0–100 in Stages 1–2; may exceed 100 in Final Sequence). */
    public int fear;

    /** Guilt value (only meaningful during Sub-Phase C / ending). */
    public int guilt;

    /** Current phase objective text (spec §6.3). */
    public String objective;

    /** When true, the Guilt line is drawn in the statistics corner (spec §6.2). */
    public boolean showGuilt;

    /** Restore all counters to their initial values. */
    public void reset() {
        pellets = 0;
        fear = 0;
        guilt = 0;
        objective = "";
        showGuilt = false;
    }
}
