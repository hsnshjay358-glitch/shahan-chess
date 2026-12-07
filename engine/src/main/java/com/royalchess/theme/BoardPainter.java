package com.royalchess.theme;

/**
 * Draws the board and pieces through {@link Gfx}. Geometry rules:
 * outer square of side {@code size}; frame thickness {@link #frame(float)}; 8x8 cells inside.
 * File 0..7 = a..h, rank 0..7 = 1..8. When {@code flipped} the board is seen from Black's side.
 */
public final class BoardPainter {
    private BoardPainter() {}

    public static final int HINT_NONE = 0, HINT_MOVE = 1, HINT_CAPTURE = 2;

    public static float frame(float size) { return size * 0.052f; }

    public static float cell(float size) { return (size - 2 * frame(size)) / 8f; }

    /** Top-left x of a square, relative to the board origin. */
    public static float squareX(float size, int file, boolean flipped) {
        int col = flipped ? 7 - file : file;
        return frame(size) + col * cell(size);
    }

    public static float squareY(float size, int rank, boolean flipped) {
        int row = flipped ? rank : 7 - rank;
        return frame(size) + row * cell(size);
    }

    /** Maps a point on the board to a square index (rank*8+file), or -1 if outside the grid. */
    public static int hitTest(float size, float px, float py, boolean flipped) {
        float f = frame(size), c = cell(size);
        float gx = px - f, gy = py - f;
        if (gx < 0 || gy < 0 || gx >= 8 * c || gy >= 8 * c) return -1;
        int col = (int) (gx / c), row = (int) (gy / c);
        int file = flipped ? 7 - col : col;
        int rank = flipped ? row : 7 - row;
        return rank * 8 + file;
    }

    /** Static layer: frame, squares and (optionally) coordinate labels. Cache it as a bitmap. */
    public static void drawBase(Gfx g, Theme t, float size, boolean flipped, boolean coords) {
        float f = frame(size), c = cell(size);
        g.fillRectGradientV(0, 0, size, size, t.frameTop, t.frameBottom);
        g.strokeRect(size * 0.006f, size * 0.006f, size - size * 0.012f, size - size * 0.012f,
                Math.max(1f, size * 0.004f), t.frameInner);
        g.fillRect(f - size * 0.006f, f - size * 0.006f, 8 * c + size * 0.012f, 8 * c + size * 0.012f, t.frameInner);
        for (int rank = 0; rank < 8; rank++) {
            for (int file = 0; file < 8; file++) {
                boolean light = isLight(file, rank);
                float x = squareX(size, file, flipped), y = squareY(size, rank, flipped);
                g.fillRectGradientV(x, y, c + 0.6f, c + 0.6f,
                        light ? t.lightTop : t.darkTop, light ? t.lightBottom : t.darkBottom);
            }
        }
        if (coords) {
            float ts = f * 0.62f;
            for (int i = 0; i < 8; i++) {
                int file = flipped ? 7 - i : i;
                float cx = f + i * c + c / 2f;
                g.drawText(String.valueOf((char) ('a' + file)), cx, size - f * 0.24f, ts, t.coord, Gfx.ALIGN_CENTER, true);
                int rank = flipped ? i : 7 - i;
                float cy = f + i * c + c / 2f + ts * 0.35f;
                g.drawText(String.valueOf((char) ('1' + rank)), f * 0.5f, cy, ts, t.coord, Gfx.ALIGN_CENTER, true);
            }
        }
    }

    public static boolean isLight(int file, int rank) {
        return ((file + rank) & 1) == 1;
    }

    public static void drawSquareFill(Gfx g, int color, float x, float y, float cell) {
        g.fillRect(x, y, cell, cell, color);
    }

    /** Legal-move hint: dot for quiet moves, ring for captures. */
    public static void drawHint(Gfx g, Theme t, int kind, boolean lightSquare, float x, float y, float cell) {
        int col = lightSquare ? t.hintLight : t.hintDark;
        if (kind == HINT_MOVE) {
            g.fillCircle(x + cell / 2f, y + cell / 2f, cell * 0.17f, col);
        } else if (kind == HINT_CAPTURE) {
            g.strokeCircle(x + cell / 2f, y + cell / 2f, cell * 0.44f, cell * 0.075f, col);
        }
    }

    /**
     * Draws one piece in the cell at (x, y). {@code piece}: +1..+6 white, -1..-6 black.
     */
    public static void drawPiece(Gfx g, Theme t, int piece, float x, float y, float cell) {
        int type = Math.abs(piece);
        Theme.PieceStyle st = piece > 0 ? t.white : t.black;
        float s = cell / 100f;
        g.save();
        g.translate(x, y);
        g.scale(s, s);
        PathData[] fills = t.art.fills(type);
        if (st.halo != 0) {
            for (PathData p : fills) g.strokePath(p, 6.2f, st.halo);
        }
        for (PathData p : fills) {
            g.fillPath(p, st.fillTop, st.fillBottom, 8f, 92f);
            g.strokePath(p, 2.4f, st.outline);
        }
        for (PathData p : t.art.details(type)) {
            g.strokePath(p, 1.9f, st.detail);
        }
        g.restore();
    }
}
