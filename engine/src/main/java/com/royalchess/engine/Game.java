package com.royalchess.engine;

import static com.royalchess.engine.Chess.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A full game session: current position, move list with SAN, captured
 * pieces, undo, result, and (de)serialisation for save/continue.
 */
public final class Game {

    public enum Result {
        ONGOING, WHITE_WINS_MATE, BLACK_WINS_MATE, STALEMATE, DRAW_INSUFFICIENT,
        DRAW_REPETITION, DRAW_FIFTY, WHITE_WINS_TIME, BLACK_WINS_TIME,
        WHITE_RESIGNED, BLACK_RESIGNED
    }

    private final String startFen;
    private Position pos;
    private final List<Integer> moves = new ArrayList<>();
    private final List<String> sans = new ArrayList<>();
    private final List<Integer> captured = new ArrayList<>(); // piece captured by each move, 0 none
    private Result forcedResult = Result.ONGOING;

    public Game() {
        this(START_FEN);
    }

    public Game(String fen) {
        this.startFen = fen;
        this.pos = Position.fromFen(fen);
    }

    public Position position() { return pos; }
    public int sideToMove() { return pos.side; }
    public int moveCount() { return moves.size(); }
    public int moveAt(int i) { return moves.get(i); }
    public String sanAt(int i) { return sans.get(i); }
    public String startFen() { return startFen; }

    public int lastMove() {
        return moves.isEmpty() ? 0 : moves.get(moves.size() - 1);
    }

    public int[] legalMovesFrom(int sq) {
        int[] all = pos.legalMoves();
        int n = 0;
        int[] tmp = new int[all.length];
        for (int m : all) if (from(m) == sq) tmp[n++] = m;
        return java.util.Arrays.copyOf(tmp, n);
    }

    /** Plays a legal move; returns false (and changes nothing) if it is not legal. */
    public boolean play(int from, int to, int promo) {
        if (result() != Result.ONGOING) return false;
        int m = pos.findLegalMove(from, to, promo == 0 ? QUEEN : promo);
        if (m == 0) return false;
        return playMove(m);
    }

    public boolean playMove(int m) {
        if (result() != Result.ONGOING) return false;
        boolean legal = false;
        for (int x : pos.legalMoves()) if (x == m) { legal = true; break; }
        if (!legal) return false;
        String san = San.toSan(pos, m);
        int cap = pos.b[to(m)];
        if (flag(m) == FLAG_EP) cap = colorOf(pos.b[from(m)]) == WHITE ? -PAWN : PAWN;
        moves.add(m);
        sans.add(san);
        captured.add(cap);
        pos.makeMove(m);
        return true;
    }

    /** Takes back the last {@code count} half-moves. */
    public void undo(int count) {
        forcedResult = Result.ONGOING;
        for (int i = 0; i < count && !moves.isEmpty(); i++) {
            pos.unmakeMove();
            int last = moves.size() - 1;
            moves.remove(last);
            sans.remove(last);
            captured.remove(last);
        }
    }

    public int[] capturedBy(int color) {
        // pieces captured BY the given colour (i.e. enemy pieces)
        int[] counts = new int[7];
        for (int i = 0; i < moves.size(); i++) {
            int cap = captured.get(i);
            if (cap == 0) continue;
            boolean moverWhite = (i % 2 == 0) == (startSide() == WHITE);
            if ((moverWhite ? WHITE : BLACK) == color) counts[Math.abs(cap)]++;
        }
        return counts;
    }

    private int startSide() {
        return startFen.contains(" b ") ? BLACK : WHITE;
    }

    public void resign(int color) {
        forcedResult = color == WHITE ? Result.WHITE_RESIGNED : Result.BLACK_RESIGNED;
    }

    /**
     * The given colour ran out of time. Per FIDE, if the opponent cannot possibly
     * deliver mate with the remaining material the game is a draw instead.
     */
    public void loseOnTime(int color) {
        if (!pos.hasMatingMaterial(color ^ 1)) {
            forcedResult = Result.DRAW_INSUFFICIENT;
            return;
        }
        forcedResult = color == WHITE ? Result.BLACK_WINS_TIME : Result.WHITE_WINS_TIME;
    }

    public Result result() {
        if (forcedResult != Result.ONGOING) return forcedResult;
        switch (pos.status()) {
            case CHECKMATE:
                return pos.side == WHITE ? Result.BLACK_WINS_MATE : Result.WHITE_WINS_MATE;
            case STALEMATE: return Result.STALEMATE;
            case DRAW_INSUFFICIENT: return Result.DRAW_INSUFFICIENT;
            case DRAW_REPETITION: return Result.DRAW_REPETITION;
            case DRAW_FIFTY: return Result.DRAW_FIFTY;
            default: return Result.ONGOING;
        }
    }

    /** Opening-book aware computer move. Returns 0 if the game is over. */
    public int computeAiMove(Searcher searcher, AiLevel level, Random rnd, double timeScale) {
        if (result() != Result.ONGOING) return 0;
        if (level.useBook && startFen.equals(START_FEN)) {
            int[] hist = new int[moves.size()];
            for (int i = 0; i < hist.length; i++) hist[i] = moves.get(i);
            int bm = OpeningBook.pick(hist, hist.length, rnd);
            if (bm != 0) {
                for (int x : pos.legalMoves()) if (x == bm) return bm;
            }
        }
        return searcher.findBestMove(pos, level, rnd, timeScale);
    }

    // ------------------------------------------------------------------
    // serialisation: "<fen>|e2e4 e7e5 ..."
    // ------------------------------------------------------------------

    public String serialize() {
        StringBuilder sb = new StringBuilder(startFen).append('|');
        for (int i = 0; i < moves.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(toCoordinate(moves.get(i)));
        }
        return sb.toString();
    }

    /** @return restored game or null if the text is corrupt or contains an illegal move. */
    public static Game deserialize(String s) {
        if (s == null) return null;
        int bar = s.indexOf('|');
        if (bar < 0) return null;
        try {
            Game g = new Game(s.substring(0, bar));
            String rest = s.substring(bar + 1).trim();
            if (!rest.isEmpty()) {
                for (String tok : rest.split(" ")) {
                    int from = parseSquare(tok, 0);
                    int to = parseSquare(tok, 2);
                    int promo = promoFromMove(tok);
                    if (from < 0 || to < 0) return null;
                    int m = g.pos.findLegalMove(from, to, promo);
                    if (m == 0 || !g.playMove(m)) return null;
                }
            }
            return g;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
