package com.royalchess.engine;

import static com.royalchess.engine.Chess.*;

/** Standard Algebraic Notation (SAN) generation for the move history list. */
public final class San {
    private San() {}

    /** Produces SAN for a legal move in the given position (position is left unchanged). */
    public static String toSan(Position pos, int m) {
        int from = from(m), to = to(m), promo = promo(m), flag = flag(m);
        int piece = pos.b[from];
        int type = Math.abs(piece);
        StringBuilder sb = new StringBuilder();

        if (flag == FLAG_CASTLE) {
            sb.append(to > from ? "O-O" : "O-O-O");
        } else {
            boolean capture = pos.b[to] != 0 || flag == FLAG_EP;
            if (type == PAWN) {
                if (capture) sb.append((char) ('a' + file(from))).append('x');
            } else {
                sb.append("?PNBRQK".charAt(type));
                // disambiguation
                boolean sameFile = false, sameRank = false, ambiguous = false;
                for (int other : pos.legalMoves()) {
                    if (other == m) continue;
                    int of = from(other);
                    if (to(other) == to && pos.b[of] == piece && of != from) {
                        ambiguous = true;
                        if (file(of) == file(from)) sameFile = true;
                        if (rank(of) == rank(from)) sameRank = true;
                    }
                }
                if (ambiguous) {
                    if (!sameFile) sb.append((char) ('a' + file(from)));
                    else if (!sameRank) sb.append((char) ('1' + rank(from)));
                    else sb.append(squareName(from));
                }
                if (capture) sb.append('x');
            }
            sb.append(squareName(to));
            if (promo != 0) sb.append('=').append("?PNBRQK".charAt(promo));
        }

        pos.makeMove(m);
        boolean check = pos.inCheck();
        if (check) {
            int[] buf = new int[256];
            sb.append(pos.generateLegal(buf) == 0 ? '#' : '+');
        }
        pos.unmakeMove();
        return sb.toString();
    }
}
