package game;

/** Top-level game states (spec §10). */
public enum GameState {
    TITLE,
    STAGE1,
    STAGE2,
    MONSTER_REVEAL,
    SUB_PHASE_A,
    SUB_PHASE_B,
    SUB_PHASE_C,
    /** §5.4 ending reveal: white flash → grey ghosts → fade → WIN. */
    ENDING,
    DEATH,
    WIN
}
