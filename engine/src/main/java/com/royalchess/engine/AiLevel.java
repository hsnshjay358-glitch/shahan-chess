package com.royalchess.engine;

/** Difficulty presets for the offline computer opponent. */
public enum AiLevel {
    //        id  maxDepth timeMs noiseCp quiesce nullMove book  ttBits
    EASY(0, 2, 350, 110, false, false, false, 14),
    MEDIUM(1, 4, 900, 25, true, false, true, 16),
    HARD(2, 12, 2200, 0, true, true, true, 18);

    public final int id;
    public final int maxDepth;
    public final long timeMs;
    /** Random +/- centipawn noise added to root move scores (0 = none). */
    public final int noise;
    public final boolean quiesce;
    public final boolean nullMove;
    public final boolean useBook;
    public final int ttBits;

    AiLevel(int id, int maxDepth, long timeMs, int noise, boolean quiesce,
            boolean nullMove, boolean useBook, int ttBits) {
        this.id = id;
        this.maxDepth = maxDepth;
        this.timeMs = timeMs;
        this.noise = noise;
        this.quiesce = quiesce;
        this.nullMove = nullMove;
        this.useBook = useBook;
        this.ttBits = ttBits;
    }

    public static AiLevel fromId(int id) {
        for (AiLevel l : values()) if (l.id == id) return l;
        return MEDIUM;
    }
}
