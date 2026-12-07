package com.royalchess.core;

/** Everything the view/sound layer needs to know about one move that was just played. */
public final class MoveInfo {
    public final int move;
    public final int from, to;
    /** Signed piece that moved (before promotion). */
    public final int piece;
    /** Signed captured piece or 0. */
    public final int captured;
    /** Square the captured piece stood on (differs from {@link #to} for en passant), or -1. */
    public final int captureSquare;
    /** Promotion piece type (2..5) or 0. */
    public final int promo;
    /** Castling rook squares or -1. */
    public final int rookFrom, rookTo;
    public final String san;
    public final boolean check;
    public final boolean mate;
    public final boolean byPlayer;

    public MoveInfo(int move, int from, int to, int piece, int captured, int captureSquare, int promo,
                    int rookFrom, int rookTo, String san, boolean check, boolean mate, boolean byPlayer) {
        this.move = move;
        this.from = from;
        this.to = to;
        this.piece = piece;
        this.captured = captured;
        this.captureSquare = captureSquare;
        this.promo = promo;
        this.rookFrom = rookFrom;
        this.rookTo = rookTo;
        this.san = san;
        this.check = check;
        this.mate = mate;
        this.byPlayer = byPlayer;
    }

    /**
     * Applies this move to a 64-entry display board (+1..+6 white, -1..-6 black): removes the
     * captured piece (also en passant), moves and promotes the piece and moves the castling rook.
     */
    public void applyTo(int[] b) {
        if (captureSquare >= 0) b[captureSquare] = 0;
        b[from] = 0;
        int sign = piece > 0 ? 1 : -1;
        b[to] = promo != 0 ? sign * promo : piece;
        if (rookFrom >= 0) {
            b[rookTo] = b[rookFrom];
            b[rookFrom] = 0;
        }
    }

    /** Signed rook piece that slides during castling (for animation), or 0. */
    public int rookPiece() { return rookFrom >= 0 ? (piece > 0 ? 4 : -4) : 0; }

    public boolean isCastle() { return rookFrom >= 0; }
    public boolean isCapture() { return captured != 0; }
}
