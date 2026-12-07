package com.royalchess.engine;

import static com.royalchess.engine.Chess.*;

/**
 * Mutable chess position with full rules: legal move generation, make/unmake,
 * castling, en passant, promotion, repetition and fifty-move tracking.
 */
public final class Position {

    public enum Status {
        ONGOING, CHECKMATE, STALEMATE, DRAW_INSUFFICIENT, DRAW_REPETITION, DRAW_FIFTY
    }

    public final int[] b = new int[64];
    public int side = WHITE;
    public int castle = 0;
    /** En passant target square or -1. */
    public int ep = -1;
    public int halfmove = 0;
    public int fullmove = 1;
    public long hash;
    public final int[] kingSq = {4, 60};

    /** File of the en passant key currently mixed into {@link #hash}, or -1. */
    private int epHashFile = -1;

    // undo stack
    private int ply = 0;
    private int[] uMove = new int[256];
    private int[] uCap = new int[256];
    private int[] uCastle = new int[256];
    private int[] uEp = new int[256];
    private int[] uHalf = new int[256];
    private int[] uEpHash = new int[256];
    private long[] uHash = new long[256];
    private long[] hashHistory = new long[257];

    // ------------------------------------------------------------------
    // construction / FEN
    // ------------------------------------------------------------------

    public static Position startPos() {
        return fromFen(START_FEN);
    }

    public static Position fromFen(String fen) {
        Position p = new Position();
        String[] parts = fen.trim().split("\\s+");
        if (parts.length < 2) throw new IllegalArgumentException("bad FEN: " + fen);
        int rank = 7, file = 0;
        for (char c : parts[0].toCharArray()) {
            if (c == '/') {
                rank--;
                file = 0;
            } else if (Character.isDigit(c)) {
                file += c - '0';
            } else {
                int pc = pieceFromChar(c);
                if (pc == 0 || rank < 0 || file > 7) throw new IllegalArgumentException("bad FEN: " + fen);
                p.b[square(file, rank)] = pc;
                if (pc == KING) p.kingSq[WHITE] = square(file, rank);
                if (pc == -KING) p.kingSq[BLACK] = square(file, rank);
                file++;
            }
        }
        p.side = parts[1].equals("b") ? BLACK : WHITE;
        if (parts.length > 2) {
            for (char c : parts[2].toCharArray()) {
                if (c == 'K') p.castle |= CASTLE_WK;
                if (c == 'Q') p.castle |= CASTLE_WQ;
                if (c == 'k') p.castle |= CASTLE_BK;
                if (c == 'q') p.castle |= CASTLE_BQ;
            }
        }
        // drop rights that do not match the board
        if (p.b[4] != KING || p.b[7] != ROOK) p.castle &= ~CASTLE_WK;
        if (p.b[4] != KING || p.b[0] != ROOK) p.castle &= ~CASTLE_WQ;
        if (p.b[60] != -KING || p.b[63] != -ROOK) p.castle &= ~CASTLE_BK;
        if (p.b[60] != -KING || p.b[56] != -ROOK) p.castle &= ~CASTLE_BQ;
        p.ep = (parts.length > 3 && !parts[3].equals("-")) ? parseSquare(parts[3], 0) : -1;
        if (parts.length > 4) p.halfmove = Integer.parseInt(parts[4]);
        if (parts.length > 5) p.fullmove = Integer.parseInt(parts[5]);
        p.hash = p.computeHash();
        p.hashHistory[0] = p.hash;
        return p;
    }

    public String toFen() {
        StringBuilder sb = new StringBuilder();
        for (int r = 7; r >= 0; r--) {
            int empty = 0;
            for (int f = 0; f < 8; f++) {
                int pc = b[square(f, r)];
                if (pc == 0) {
                    empty++;
                } else {
                    if (empty > 0) sb.append(empty);
                    empty = 0;
                    sb.append(pieceChar(pc));
                }
            }
            if (empty > 0) sb.append(empty);
            if (r > 0) sb.append('/');
        }
        sb.append(side == WHITE ? " w " : " b ");
        if (castle == 0) sb.append('-');
        if ((castle & CASTLE_WK) != 0) sb.append('K');
        if ((castle & CASTLE_WQ) != 0) sb.append('Q');
        if ((castle & CASTLE_BK) != 0) sb.append('k');
        if ((castle & CASTLE_BQ) != 0) sb.append('q');
        sb.append(' ').append(ep < 0 ? "-" : squareName(ep));
        sb.append(' ').append(halfmove).append(' ').append(fullmove);
        return sb.toString();
    }

    /** Independent deep copy including undo and repetition history. */
    public Position copy() {
        Position c = new Position();
        System.arraycopy(b, 0, c.b, 0, 64);
        c.side = side;
        c.castle = castle;
        c.ep = ep;
        c.halfmove = halfmove;
        c.fullmove = fullmove;
        c.hash = hash;
        c.kingSq[0] = kingSq[0];
        c.kingSq[1] = kingSq[1];
        c.epHashFile = epHashFile;
        c.ply = ply;
        c.uMove = uMove.clone();
        c.uCap = uCap.clone();
        c.uCastle = uCastle.clone();
        c.uEp = uEp.clone();
        c.uHalf = uHalf.clone();
        c.uEpHash = uEpHash.clone();
        c.uHash = uHash.clone();
        c.hashHistory = hashHistory.clone();
        return c;
    }

    private long computeHash() {
        long h = 0;
        for (int s = 0; s < 64; s++) {
            if (b[s] != 0) h ^= ZOBRIST_PIECE[b[s] + 6][s];
        }
        if (side == BLACK) h ^= ZOBRIST_SIDE;
        h ^= ZOBRIST_CASTLE[castle];
        epHashFile = -1;
        if (ep >= 0 && epCapturePossible(ep, side)) {
            epHashFile = file(ep);
            h ^= ZOBRIST_EP[epHashFile];
        }
        return h;
    }

    /** Pseudo-legal check whether a pawn of {@code stm} could capture on the ep square. */
    private boolean epCapturePossible(int epSq, int stm) {
        int f = file(epSq);
        int pawn = stm == WHITE ? PAWN : -PAWN;
        int behind = stm == WHITE ? epSq - 8 : epSq + 8;
        if (f > 0 && b[behind - 1] == pawn) return true;
        return f < 7 && b[behind + 1] == pawn;
    }

    public int plyCount() { return ply; }

    // ------------------------------------------------------------------
    // attacks
    // ------------------------------------------------------------------

    public boolean isAttacked(int sq, int by) {
        int f = file(sq), r = rank(sq);
        // pawns
        if (by == WHITE) {
            if (r > 0) {
                if (f > 0 && b[sq - 9] == PAWN) return true;
                if (f < 7 && b[sq - 7] == PAWN) return true;
            }
        } else {
            if (r < 7) {
                if (f > 0 && b[sq + 7] == -PAWN) return true;
                if (f < 7 && b[sq + 9] == -PAWN) return true;
            }
        }
        int sign = by == WHITE ? 1 : -1;
        for (int t : KNIGHT_TARGETS[sq]) {
            if (b[t] == sign * KNIGHT) return true;
        }
        for (int t : KING_TARGETS[sq]) {
            if (b[t] == sign * KING) return true;
        }
        for (int d = 0; d < 8; d++) {
            int[] ray = RAYS[sq][d];
            for (int t : ray) {
                int pc = b[t];
                if (pc == 0) continue;
                if (pc * sign > 0) {
                    int type = Math.abs(pc);
                    if (type == QUEEN) return true;
                    if (d < 4 ? type == ROOK : type == BISHOP) return true;
                }
                break;
            }
        }
        return false;
    }

    public boolean inCheck() {
        return isAttacked(kingSq[side], side ^ 1);
    }

    // ------------------------------------------------------------------
    // move generation
    // ------------------------------------------------------------------

    /**
     * Generates pseudo-legal moves into {@code out}.
     * @param capturesOnly when true only captures and queen promotions are generated
     * @return number of moves written
     */
    public int generatePseudo(int[] out, boolean capturesOnly) {
        int n = 0;
        final int us = side;
        final int sign = us == WHITE ? 1 : -1;
        for (int from = 0; from < 64; from++) {
            int pc = b[from];
            if (pc * sign <= 0) continue;
            int type = Math.abs(pc);
            switch (type) {
                case PAWN: {
                    int f = file(from), r = rank(from);
                    int dir = us == WHITE ? 8 : -8;
                    int promoRank = us == WHITE ? 6 : 1; // rank from which a push promotes
                    int startRank = us == WHITE ? 1 : 6;
                    int one = from + dir;
                    if (b[one] == 0) {
                        if (r == promoRank) {
                            if (capturesOnly) {
                                out[n++] = move(from, one, QUEEN, FLAG_NORMAL);
                            } else {
                                out[n++] = move(from, one, QUEEN, FLAG_NORMAL);
                                out[n++] = move(from, one, ROOK, FLAG_NORMAL);
                                out[n++] = move(from, one, BISHOP, FLAG_NORMAL);
                                out[n++] = move(from, one, KNIGHT, FLAG_NORMAL);
                            }
                        } else if (!capturesOnly) {
                            out[n++] = move(from, one);
                            if (r == startRank && b[one + dir] == 0) {
                                out[n++] = move(from, one + dir, 0, FLAG_DOUBLE);
                            }
                        }
                    }
                    for (int df = -1; df <= 1; df += 2) {
                        int nf = f + df;
                        if (nf < 0 || nf > 7) continue;
                        int to = one + df;
                        int target = b[to];
                        if (target * sign < 0) {
                            if (r == promoRank) {
                                out[n++] = move(from, to, QUEEN, FLAG_NORMAL);
                                if (!capturesOnly) {
                                    out[n++] = move(from, to, ROOK, FLAG_NORMAL);
                                    out[n++] = move(from, to, BISHOP, FLAG_NORMAL);
                                    out[n++] = move(from, to, KNIGHT, FLAG_NORMAL);
                                }
                            } else {
                                out[n++] = move(from, to);
                            }
                        } else if (to == ep && target == 0) {
                            out[n++] = move(from, to, 0, FLAG_EP);
                        }
                    }
                    break;
                }
                case KNIGHT:
                    for (int to : KNIGHT_TARGETS[from]) {
                        int t = b[to];
                        if (t * sign > 0) continue;
                        if (capturesOnly && t == 0) continue;
                        out[n++] = move(from, to);
                    }
                    break;
                case KING:
                    for (int to : KING_TARGETS[from]) {
                        int t = b[to];
                        if (t * sign > 0) continue;
                        if (capturesOnly && t == 0) continue;
                        out[n++] = move(from, to);
                    }
                    if (!capturesOnly) n = genCastles(out, n);
                    break;
                default: {
                    int d0 = type == BISHOP ? 4 : 0;
                    int d1 = type == ROOK ? 4 : 8;
                    for (int d = d0; d < d1; d++) {
                        for (int to : RAYS[from][d]) {
                            int t = b[to];
                            if (t * sign > 0) break;
                            if (t == 0) {
                                if (!capturesOnly) out[n++] = move(from, to);
                            } else {
                                out[n++] = move(from, to);
                                break;
                            }
                        }
                    }
                }
            }
        }
        return n;
    }

    private int genCastles(int[] out, int n) {
        if (side == WHITE) {
            if ((castle & CASTLE_WK) != 0 && b[5] == 0 && b[6] == 0 && b[7] == ROOK
                    && !isAttacked(4, BLACK) && !isAttacked(5, BLACK) && !isAttacked(6, BLACK)) {
                out[n++] = move(4, 6, 0, FLAG_CASTLE);
            }
            if ((castle & CASTLE_WQ) != 0 && b[3] == 0 && b[2] == 0 && b[1] == 0 && b[0] == ROOK
                    && !isAttacked(4, BLACK) && !isAttacked(3, BLACK) && !isAttacked(2, BLACK)) {
                out[n++] = move(4, 2, 0, FLAG_CASTLE);
            }
        } else {
            if ((castle & CASTLE_BK) != 0 && b[61] == 0 && b[62] == 0 && b[63] == -ROOK
                    && !isAttacked(60, WHITE) && !isAttacked(61, WHITE) && !isAttacked(62, WHITE)) {
                out[n++] = move(60, 62, 0, FLAG_CASTLE);
            }
            if ((castle & CASTLE_BQ) != 0 && b[59] == 0 && b[58] == 0 && b[57] == 0 && b[56] == -ROOK
                    && !isAttacked(60, WHITE) && !isAttacked(59, WHITE) && !isAttacked(58, WHITE)) {
                out[n++] = move(60, 58, 0, FLAG_CASTLE);
            }
        }
        return n;
    }

    /** Generates fully legal moves into {@code out} (needs room for 256 entries). */
    public int generateLegal(int[] out) {
        int[] tmp = new int[256];
        int cnt = generatePseudo(tmp, false);
        int n = 0;
        for (int i = 0; i < cnt; i++) {
            if (isLegalPseudo(tmp[i])) out[n++] = tmp[i];
        }
        return n;
    }

    /** Legal captures (and queen promotions) for quiescence search. */
    public int generateLegalCaptures(int[] out) {
        int[] tmp = new int[256];
        int cnt = generatePseudo(tmp, true);
        int n = 0;
        for (int i = 0; i < cnt; i++) {
            if (isLegalPseudo(tmp[i])) out[n++] = tmp[i];
        }
        return n;
    }

    /** Tests whether a pseudo-legal move leaves the mover's king safe. */
    public boolean isLegalPseudo(int m) {
        int us = side;
        makeMove(m);
        boolean ok = !isAttacked(kingSq[us], us ^ 1);
        unmakeMove();
        return ok;
    }

    /** All legal moves as an int[] (convenience for UI and tests). */
    public int[] legalMoves() {
        int[] buf = new int[256];
        int n = generateLegal(buf);
        return java.util.Arrays.copyOf(buf, n);
    }

    /** Finds the legal move matching from/to (and promotion piece type, 0 = none/any queen). */
    public int findLegalMove(int from, int to, int promo) {
        for (int m : legalMoves()) {
            if (from(m) == from && to(m) == to) {
                int p = promo(m);
                if (p == 0 || p == promo) return m;
            }
        }
        return 0;
    }

    public boolean isPromotionMove(int from, int to) {
        for (int m : legalMoves()) {
            if (from(m) == from && to(m) == to && promo(m) != 0) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // make / unmake
    // ------------------------------------------------------------------

    private void ensureCapacity() {
        if (ply + 2 >= uMove.length) {
            int n = uMove.length * 2;
            uMove = java.util.Arrays.copyOf(uMove, n);
            uCap = java.util.Arrays.copyOf(uCap, n);
            uCastle = java.util.Arrays.copyOf(uCastle, n);
            uEp = java.util.Arrays.copyOf(uEp, n);
            uHalf = java.util.Arrays.copyOf(uHalf, n);
            uEpHash = java.util.Arrays.copyOf(uEpHash, n);
            uHash = java.util.Arrays.copyOf(uHash, n);
            hashHistory = java.util.Arrays.copyOf(hashHistory, n + 1);
        }
    }

    public void makeMove(int m) {
        ensureCapacity();
        final int from = from(m), to = to(m), promo = promo(m), flag = flag(m);
        final int piece = b[from];
        final int us = side;
        final int sign = us == WHITE ? 1 : -1;
        int cap = b[to];

        uMove[ply] = m;
        uCastle[ply] = castle;
        uEp[ply] = ep;
        uHalf[ply] = halfmove;
        uHash[ply] = hash;
        uEpHash[ply] = epHashFile;

        long h = hash;
        if (epHashFile >= 0) h ^= ZOBRIST_EP[epHashFile];
        ep = -1;
        halfmove++;
        if (Math.abs(piece) == PAWN) halfmove = 0;

        if (flag == FLAG_EP) {
            int capSq = us == WHITE ? to - 8 : to + 8;
            cap = b[capSq];
            b[capSq] = 0;
            h ^= ZOBRIST_PIECE[cap + 6][capSq];
        } else if (cap != 0) {
            h ^= ZOBRIST_PIECE[cap + 6][to];
        }
        if (cap != 0) halfmove = 0;
        uCap[ply] = cap;

        int placed = promo != 0 ? sign * promo : piece;
        h ^= ZOBRIST_PIECE[piece + 6][from];
        h ^= ZOBRIST_PIECE[placed + 6][to];
        b[from] = 0;
        b[to] = placed;

        if (flag == FLAG_CASTLE) {
            int rookFrom, rookTo;
            if (to > from) { rookFrom = from + 3; rookTo = from + 1; }
            else { rookFrom = from - 4; rookTo = from - 1; }
            int rook = b[rookFrom];
            b[rookFrom] = 0;
            b[rookTo] = rook;
            h ^= ZOBRIST_PIECE[rook + 6][rookFrom];
            h ^= ZOBRIST_PIECE[rook + 6][rookTo];
        } else if (flag == FLAG_DOUBLE) {
            ep = (from + to) / 2;
        }
        if (Math.abs(piece) == KING) kingSq[us] = to;

        h ^= ZOBRIST_CASTLE[castle];
        castle &= CASTLE_MASK[from] & CASTLE_MASK[to];
        h ^= ZOBRIST_CASTLE[castle];

        h ^= ZOBRIST_SIDE;
        side = us ^ 1;
        if (us == BLACK) fullmove++;

        epHashFile = -1;
        if (ep >= 0 && epCapturePossible(ep, side)) {
            epHashFile = file(ep);
            h ^= ZOBRIST_EP[epHashFile];
        }
        hash = h;
        ply++;
        hashHistory[ply] = hash;
    }

    public void unmakeMove() {
        ply--;
        final int m = uMove[ply];
        final int from = from(m), to = to(m), promo = promo(m), flag = flag(m);
        side ^= 1;
        final int us = side;
        final int sign = us == WHITE ? 1 : -1;
        if (us == BLACK) fullmove--;

        int piece = promo != 0 ? sign * PAWN : b[to];
        b[from] = piece;
        b[to] = 0;
        int cap = uCap[ply];
        if (flag == FLAG_EP) {
            b[us == WHITE ? to - 8 : to + 8] = cap;
        } else {
            b[to] = cap;
        }
        if (flag == FLAG_CASTLE) {
            int rookFrom, rookTo;
            if (to > from) { rookFrom = from + 3; rookTo = from + 1; }
            else { rookFrom = from - 4; rookTo = from - 1; }
            b[rookFrom] = b[rookTo];
            b[rookTo] = 0;
        }
        if (Math.abs(piece) == KING) kingSq[us] = from;

        castle = uCastle[ply];
        ep = uEp[ply];
        halfmove = uHalf[ply];
        hash = uHash[ply];
        epHashFile = uEpHash[ply];
    }

    /** Null move for search pruning (changes side and clears en passant only). */
    public void makeNullMove() {
        ensureCapacity();
        uMove[ply] = 0;
        uCastle[ply] = castle;
        uEp[ply] = ep;
        uHalf[ply] = halfmove;
        uHash[ply] = hash;
        uEpHash[ply] = epHashFile;
        uCap[ply] = 0;
        long h = hash;
        if (epHashFile >= 0) h ^= ZOBRIST_EP[epHashFile];
        epHashFile = -1;
        ep = -1;
        h ^= ZOBRIST_SIDE;
        side ^= 1;
        halfmove++;
        hash = h;
        ply++;
        hashHistory[ply] = hash;
    }

    public void unmakeNullMove() {
        ply--;
        side ^= 1;
        castle = uCastle[ply];
        ep = uEp[ply];
        halfmove = uHalf[ply];
        hash = uHash[ply];
        epHashFile = uEpHash[ply];
    }

    // ------------------------------------------------------------------
    // game status
    // ------------------------------------------------------------------

    /** How many times the current position has occurred (including now). */
    public int repetitionCount() {
        int count = 1;
        int limit = Math.max(0, ply - halfmove);
        for (int i = ply - 2; i >= limit; i -= 2) {
            if (hashHistory[i] == hash) count++;
        }
        return count;
    }

    public boolean hasInsufficientMaterial() {
        int knights = 0, bishops = 0;
        int lightBishops = 0, darkBishops = 0;
        for (int s = 0; s < 64; s++) {
            int t = Math.abs(b[s]);
            if (t == 0 || t == KING) continue;
            if (t == PAWN || t == ROOK || t == QUEEN) return false;
            if (t == KNIGHT) {
                knights++;
            } else {
                bishops++;
                if (((file(s) + rank(s)) & 1) == 0) darkBishops++; else lightBishops++;
            }
        }
        if (knights + bishops <= 1) return true;
        // only bishops, all on one colour complex
        return knights == 0 && (lightBishops == 0 || darkBishops == 0);
    }

    /** True if the given colour still has material that could deliver mate. */
    public boolean hasMatingMaterial(int color) {
        int sign = color == WHITE ? 1 : -1;
        int minors = 0, light = 0, dark = 0;
        for (int s = 0; s < 64; s++) {
            int p = b[s] * sign;
            if (p <= 0 || p == KING) continue;
            if (p == PAWN || p == ROOK || p == QUEEN) return true;
            minors++;
            if (p == BISHOP) {
                if (((file(s) + rank(s)) & 1) == 0) dark++; else light++;
            }
        }
        if (minors >= 2) {
            // two or more bishops all on one colour cannot mate alone
            if (minors == light || minors == dark) return false;
            return true;
        }
        // a lone minor can only mate with help from an enemy piece
        if (minors == 1) return opponentHasNonKing(color);
        return false;
    }

    private boolean opponentHasNonKing(int color) {
        int sign = color == WHITE ? -1 : 1;
        for (int s = 0; s < 64; s++) {
            int p = b[s] * sign;
            if (p > 0 && p != KING) return true;
        }
        return false;
    }

    public Status status() {
        int[] buf = new int[256];
        if (generateLegal(buf) == 0) {
            return inCheck() ? Status.CHECKMATE : Status.STALEMATE;
        }
        if (hasInsufficientMaterial()) return Status.DRAW_INSUFFICIENT;
        if (repetitionCount() >= 3) return Status.DRAW_REPETITION;
        if (halfmove >= 100) return Status.DRAW_FIFTY;
        return Status.ONGOING;
    }

    // ------------------------------------------------------------------
    // perft (for validation)
    // ------------------------------------------------------------------

    public long perft(int depth) {
        if (depth == 0) return 1;
        int[] moves = new int[256];
        int n = generatePseudo(moves, false);
        long nodes = 0;
        for (int i = 0; i < n; i++) {
            int us = side;
            makeMove(moves[i]);
            if (!isAttacked(kingSq[us], us ^ 1)) {
                nodes += depth == 1 ? 1 : perft(depth - 1);
            }
            unmakeMove();
        }
        return nodes;
    }
}
