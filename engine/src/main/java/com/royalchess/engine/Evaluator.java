package com.royalchess.engine;

import static com.royalchess.engine.Chess.*;

/**
 * Static evaluation: material, piece-square tables (tapered king), bishop pair,
 * passed and doubled pawns. Returns centipawns from the side to move's view.
 */
public final class Evaluator {
    private Evaluator() {}

    public static final int[] VALUE = {0, 100, 320, 330, 500, 900, 0};

    // Tables are written from White's point of view with rank 8 on the first row.
    private static final int[] PAWN_T = {
            0, 0, 0, 0, 0, 0, 0, 0,
            50, 50, 50, 50, 50, 50, 50, 50,
            10, 10, 20, 30, 30, 20, 10, 10,
            5, 5, 10, 25, 25, 10, 5, 5,
            0, 0, 0, 20, 20, 0, 0, 0,
            5, -5, -10, 0, 0, -10, -5, 5,
            5, 10, 10, -20, -20, 10, 10, 5,
            0, 0, 0, 0, 0, 0, 0, 0};
    private static final int[] KNIGHT_T = {
            -50, -40, -30, -30, -30, -30, -40, -50,
            -40, -20, 0, 0, 0, 0, -20, -40,
            -30, 0, 10, 15, 15, 10, 0, -30,
            -30, 5, 15, 20, 20, 15, 5, -30,
            -30, 0, 15, 20, 20, 15, 0, -30,
            -30, 5, 10, 15, 15, 10, 5, -30,
            -40, -20, 0, 5, 5, 0, -20, -40,
            -50, -40, -30, -30, -30, -30, -40, -50};
    private static final int[] BISHOP_T = {
            -20, -10, -10, -10, -10, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 5, 10, 10, 5, 0, -10,
            -10, 5, 5, 10, 10, 5, 5, -10,
            -10, 0, 10, 10, 10, 10, 0, -10,
            -10, 10, 10, 10, 10, 10, 10, -10,
            -10, 5, 0, 0, 0, 0, 5, -10,
            -20, -10, -10, -10, -10, -10, -10, -20};
    private static final int[] ROOK_T = {
            0, 0, 0, 0, 0, 0, 0, 0,
            5, 10, 10, 10, 10, 10, 10, 5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            0, 0, 0, 5, 5, 0, 0, 0};
    private static final int[] QUEEN_T = {
            -20, -10, -10, -5, -5, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 5, 5, 5, 5, 0, -10,
            -5, 0, 5, 5, 5, 5, 0, -5,
            0, 0, 5, 5, 5, 5, 0, -5,
            -10, 5, 5, 5, 5, 5, 0, -10,
            -10, 0, 5, 0, 0, 0, 0, -10,
            -20, -10, -10, -5, -5, -10, -10, -20};
    private static final int[] KING_MG = {
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -20, -30, -30, -40, -40, -30, -30, -20,
            -10, -20, -20, -20, -20, -20, -20, -10,
            20, 20, 0, 0, 0, 0, 20, 20,
            20, 30, 10, 0, 0, 10, 30, 20};
    private static final int[] KING_EG = {
            -50, -40, -30, -20, -20, -30, -40, -50,
            -30, -20, -10, 0, 0, -10, -20, -30,
            -30, -10, 20, 30, 30, 20, -10, -30,
            -30, -10, 30, 40, 40, 30, -10, -30,
            -30, -10, 30, 40, 40, 30, -10, -30,
            -30, -10, 20, 30, 30, 20, -10, -30,
            -30, -30, 0, 0, 0, 0, -30, -30,
            -50, -30, -30, -30, -30, -30, -30, -50};

    private static final int[][] PST = {null, PAWN_T, KNIGHT_T, BISHOP_T, ROOK_T, QUEEN_T};

    /** Index into a white-oriented table for a square seen by the given colour. */
    private static int idx(int sq, int color) {
        return color == WHITE ? (7 - rank(sq)) * 8 + file(sq) : rank(sq) * 8 + file(sq);
    }

    /** Total non-pawn, non-king material of both sides (phase indicator). */
    public static int phaseMaterial(Position pos) {
        int m = 0;
        for (int s = 0; s < 64; s++) {
            int t = Math.abs(pos.b[s]);
            if (t >= KNIGHT && t <= QUEEN) m += VALUE[t];
        }
        return m;
    }

    public static int evaluate(Position pos) {
        int[] score = new int[2];
        int[] bishops = new int[2];
        int[][] pawnsOnFile = new int[2][8];
        int mat = phaseMaterial(pos);
        // phase 0..1: endgame weight grows as material disappears (full = 2*(2*320+2*330+2*500+900)=6200)
        int egWeight = Math.max(0, Math.min(256, (4000 - mat) * 256 / 4000));

        for (int s = 0; s < 64; s++) {
            int p = pos.b[s];
            if (p == 0) continue;
            int color = colorOf(p);
            int t = Math.abs(p);
            int v;
            if (t == KING) {
                int i = idx(s, color);
                v = (KING_MG[i] * (256 - egWeight) + KING_EG[i] * egWeight) >> 8;
            } else {
                v = VALUE[t] + PST[t][idx(s, color)];
                if (t == BISHOP) bishops[color]++;
                if (t == PAWN) pawnsOnFile[color][file(s)]++;
            }
            score[color] += v;
        }
        for (int c = 0; c < 2; c++) {
            if (bishops[c] >= 2) score[c] += 30;
            for (int f = 0; f < 8; f++) {
                if (pawnsOnFile[c][f] > 1) score[c] -= 12 * (pawnsOnFile[c][f] - 1);
            }
        }
        // passed pawns
        for (int s = 0; s < 64; s++) {
            int p = pos.b[s];
            if (Math.abs(p) != PAWN) continue;
            int color = colorOf(p);
            if (isPassed(pos, s, color)) {
                int advance = color == WHITE ? rank(s) : 7 - rank(s); // 1..6
                score[color] += 10 + advance * advance * 3;
            }
        }
        int diff = score[WHITE] - score[BLACK];
        return (pos.side == WHITE ? diff : -diff) + 8;
    }

    private static boolean isPassed(Position pos, int sq, int color) {
        int f = file(sq), r = rank(sq);
        int enemyPawn = color == WHITE ? -PAWN : PAWN;
        int step = color == WHITE ? 1 : -1;
        for (int rr = r + step; rr >= 0 && rr < 8; rr += step) {
            for (int ff = Math.max(0, f - 1); ff <= Math.min(7, f + 1); ff++) {
                if (pos.b[square(ff, rr)] == enemyPawn) return false;
            }
        }
        return true;
    }
}
