package com.royalchess.engine;

/**
 * Shared constants, precomputed tables and move encoding helpers.
 *
 * Squares are 0..63 with square = rank * 8 + file (a1 = 0, h1 = 7, a8 = 56).
 * Pieces: 0 empty, +1..+6 white P N B R Q K, -1..-6 black P N B R Q K.
 * Moves are packed into one int: from | to << 6 | promo << 12 | flag << 15.
 */
public final class Chess {
    private Chess() {}

    public static final int WHITE = 0;
    public static final int BLACK = 1;

    public static final int EMPTY = 0;
    public static final int PAWN = 1, KNIGHT = 2, BISHOP = 3, ROOK = 4, QUEEN = 5, KING = 6;

    public static final int CASTLE_WK = 1, CASTLE_WQ = 2, CASTLE_BK = 4, CASTLE_BQ = 8;

    public static final int FLAG_NORMAL = 0, FLAG_DOUBLE = 1, FLAG_EP = 2, FLAG_CASTLE = 3;

    public static final String START_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    // ---- move encoding -------------------------------------------------

    public static int move(int from, int to) {
        return from | (to << 6);
    }

    public static int move(int from, int to, int promo, int flag) {
        return from | (to << 6) | (promo << 12) | (flag << 15);
    }

    public static int from(int m) { return m & 63; }
    public static int to(int m) { return (m >> 6) & 63; }
    public static int promo(int m) { return (m >> 12) & 7; }
    public static int flag(int m) { return (m >> 15) & 7; }

    // ---- square helpers ------------------------------------------------

    public static int file(int sq) { return sq & 7; }
    public static int rank(int sq) { return sq >> 3; }
    public static int square(int file, int rank) { return rank * 8 + file; }

    public static String squareName(int sq) {
        return "" + (char) ('a' + file(sq)) + (char) ('1' + rank(sq));
    }

    /** @return square index or -1 if the text is not a valid square name. */
    public static int parseSquare(String s, int offset) {
        if (s.length() < offset + 2) return -1;
        int f = s.charAt(offset) - 'a';
        int r = s.charAt(offset + 1) - '1';
        if (f < 0 || f > 7 || r < 0 || r > 7) return -1;
        return square(f, r);
    }

    public static char pieceChar(int piece) {
        char c = "?PNBRQK".charAt(Math.abs(piece));
        return piece < 0 ? Character.toLowerCase(c) : c;
    }

    public static int pieceFromChar(char c) {
        int t = "PNBRQK".indexOf(Character.toUpperCase(c)) + 1;
        if (t == 0) return 0;
        return Character.isUpperCase(c) ? t : -t;
    }

    public static int colorOf(int piece) { return piece > 0 ? WHITE : BLACK; }

    /** Long algebraic ("e2e4", "e7e8q") used for saving games. */
    public static String toCoordinate(int m) {
        String s = squareName(from(m)) + squareName(to(m));
        int p = promo(m);
        if (p != 0) s += promoChar(p);
        return s;
    }

    /** Lower-case letter for a promotion piece type (N, B, R, Q). */
    public static char promoChar(int type) {
        return "?pnbrqk".charAt(type);
    }

    /** Promotion piece type for a letter at {@code index} of a coordinate move, or 0 if absent. */
    public static int promoFromMove(String coord) {
        if (coord.length() < 5) return 0;
        int t = "?pnbrqk".indexOf(Character.toLowerCase(coord.charAt(4)));
        return t < 2 ? 0 : t;
    }

    // ---- precomputed attack tables ------------------------------------

    /** Direction vectors as {dFile, dRank}: N, E, S, W, NE, SE, SW, NW. */
    static final int[][] DIRS = {
            {0, 1}, {1, 0}, {0, -1}, {-1, 0}, {1, 1}, {1, -1}, {-1, -1}, {-1, 1}
    };

    static final int[][][] RAYS = new int[64][8][];
    static final int[][] KNIGHT_TARGETS = new int[64][];
    static final int[][] KING_TARGETS = new int[64][];

    static final int[] CASTLE_MASK = new int[64];

    static final long[][] ZOBRIST_PIECE = new long[13][64];
    static final long ZOBRIST_SIDE;
    static final long[] ZOBRIST_CASTLE = new long[16];
    static final long[] ZOBRIST_EP = new long[8];

    static {
        for (int sq = 0; sq < 64; sq++) {
            int f = file(sq), r = rank(sq);
            for (int d = 0; d < 8; d++) {
                int n = 0;
                int[] tmp = new int[7];
                int cf = f + DIRS[d][0], cr = r + DIRS[d][1];
                while (cf >= 0 && cf < 8 && cr >= 0 && cr < 8) {
                    tmp[n++] = square(cf, cr);
                    cf += DIRS[d][0];
                    cr += DIRS[d][1];
                }
                RAYS[sq][d] = java.util.Arrays.copyOf(tmp, n);
            }
            int[][] kn = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
            int[] kt = new int[8];
            int kc = 0;
            for (int[] k : kn) {
                int nf = f + k[0], nr = r + k[1];
                if (nf >= 0 && nf < 8 && nr >= 0 && nr < 8) kt[kc++] = square(nf, nr);
            }
            KNIGHT_TARGETS[sq] = java.util.Arrays.copyOf(kt, kc);
            int[] gt = new int[8];
            int gc = 0;
            for (int d = 0; d < 8; d++) {
                int nf = f + DIRS[d][0], nr = r + DIRS[d][1];
                if (nf >= 0 && nf < 8 && nr >= 0 && nr < 8) gt[gc++] = square(nf, nr);
            }
            KING_TARGETS[sq] = java.util.Arrays.copyOf(gt, gc);
            CASTLE_MASK[sq] = 15;
        }
        CASTLE_MASK[4] &= ~(CASTLE_WK | CASTLE_WQ);
        CASTLE_MASK[0] &= ~CASTLE_WQ;
        CASTLE_MASK[7] &= ~CASTLE_WK;
        CASTLE_MASK[60] &= ~(CASTLE_BK | CASTLE_BQ);
        CASTLE_MASK[56] &= ~CASTLE_BQ;
        CASTLE_MASK[63] &= ~CASTLE_BK;

        long seed = 0x9E3779B97F4A7C15L;
        for (int p = 0; p < 13; p++) {
            for (int s = 0; s < 64; s++) {
                seed = next(seed);
                ZOBRIST_PIECE[p][s] = seed;
            }
        }
        seed = next(seed);
        ZOBRIST_SIDE = seed;
        for (int i = 0; i < 16; i++) {
            seed = next(seed);
            ZOBRIST_CASTLE[i] = seed;
        }
        for (int i = 0; i < 8; i++) {
            seed = next(seed);
            ZOBRIST_EP[i] = seed;
        }
    }

    /** SplitMix64 step: deterministic, good enough for Zobrist keys. */
    private static long next(long x) {
        x += 0x9E3779B97F4A7C15L;
        long z = x;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
