package com.royalchess.core;

import static com.royalchess.engine.Chess.*;

import com.royalchess.engine.AiLevel;
import com.royalchess.engine.Chess;
import com.royalchess.engine.Game;
import com.royalchess.engine.Position;

/**
 * All gameplay logic of one session, independent of Android: selection and legal-move
 * targets, promotion flow, the computer's turn, undo, restart, resign, chess clocks and
 * save/restore. The UI only renders its state and forwards taps.
 * <p>Not thread safe: call everything from one (the UI) thread.</p>
 */
public final class GameController {

    public interface TimeSource {
        long nowMs();
    }

    public interface Listener {
        /** A move was played (by the player or the computer). */
        void onMoveMade(MoveInfo info);
        /** The whole position changed without a move (undo, restart, restore). */
        void onPositionReset();
        void onSelectionChanged();
        /** Whose turn / thinking / check status changed. */
        void onStatusChanged();
        void onClockChanged();
        void onPromotionRequested(int from, int to);
        void onGameOver(Game.Result result);
    }

    public static final Listener NOOP = new Listener() {
        public void onMoveMade(MoveInfo info) {}
        public void onPositionReset() {}
        public void onSelectionChanged() {}
        public void onStatusChanged() {}
        public void onClockChanged() {}
        public void onPromotionRequested(int from, int to) {}
        public void onGameOver(Game.Result result) {}
    };

    private final GameConfig cfg;
    private final AiRunner runner;
    private final TimeSource time;
    private Listener listener = NOOP;

    private Game game;
    private int selected = -1;
    private int[] selectedMoves = new int[0];
    private int promoFrom = -1, promoTo = -1;

    private boolean aiThinking;
    private int aiToken;

    private final long[] clockMs = new long[2];
    private long lastTickMs;
    private boolean clockRunning;
    private boolean started;
    private boolean overNotified;
    /** A clock reached zero: undo would only run into the same flag again, so it is disabled. */
    private boolean flagFell;

    private boolean autoQueen;

    public GameController(GameConfig cfg, AiRunner runner, TimeSource time) {
        this.cfg = cfg;
        this.runner = runner;
        this.time = time;
        this.game = new Game();
        resetClocks();
    }

    public void setListener(Listener l) { this.listener = l == null ? NOOP : l; }
    public void setAutoQueen(boolean v) { this.autoQueen = v; }

    // ------------------------------------------------------------------
    // lifecycle
    // ------------------------------------------------------------------

    /** Starts (or resumes) play: runs the clock and asks the computer to move if it is its turn. */
    public void start() {
        started = true;
        resume();
    }

    public void resume() {
        if (!started || isOver()) return;
        lastTickMs = time.nowMs();
        clockRunning = true;
        requestAiIfNeeded();
    }

    /** Called when the screen is hidden: stops the clock and any running search. */
    public void pause() {
        if (clockRunning) tick();
        clockRunning = false;
        if (aiThinking) {
            aiToken++;
            aiThinking = false;
            runner.cancel();
            listener.onStatusChanged();
        }
    }

    public void shutdown() {
        listener = NOOP;
        aiToken++;
        aiThinking = false;
        runner.cancel();
        clockRunning = false;
    }

    private void resetClocks() {
        long start = cfg.clockSeconds > 0 ? cfg.clockSeconds * 1000L : 0L;
        clockMs[WHITE] = start;
        clockMs[BLACK] = start;
    }

    // ------------------------------------------------------------------
    // read-only state for the view
    // ------------------------------------------------------------------

    public GameConfig config() { return cfg; }
    public int playerColor() { return cfg.playerColor; }
    public int aiColor() { return cfg.playerColor ^ 1; }
    public int pieceAt(int sq) { return game.position().b[sq]; }
    public int sideToMove() { return game.sideToMove(); }
    public boolean isPlayersTurn() { return !isOver() && game.sideToMove() == cfg.playerColor; }
    public boolean isAiThinking() { return aiThinking; }
    public boolean isOver() { return game.result() != Game.Result.ONGOING; }
    public Game.Result result() { return game.result(); }
    public int moveCount() { return game.moveCount(); }
    public String sanAt(int i) { return game.sanAt(i); }
    public int[] capturedBy(int color) { return game.capturedBy(color); }
    public int selectedSquare() { return selected; }
    public boolean isPromotionPending() { return promoFrom >= 0; }
    public boolean hasClockLimit() { return cfg.clockSeconds > 0; }

    /** Remaining (countdown) or elapsed (no limit) time of a colour in milliseconds. */
    public long clockMs(int color) { return clockMs[color]; }

    public int lastMoveFrom() {
        int m = game.lastMove();
        return m == 0 ? -1 : from(m);
    }

    public int lastMoveTo() {
        int m = game.lastMove();
        return m == 0 ? -1 : to(m);
    }

    /** Square of the king that is currently in check, or -1. */
    public int checkedKingSquare() {
        Position p = game.position();
        return p.inCheck() ? p.kingSq[p.side] : -1;
    }

    public boolean isTarget(int sq) {
        for (int m : selectedMoves) if (to(m) == sq) return true;
        return false;
    }

    public boolean isCaptureTarget(int sq) {
        for (int m : selectedMoves) {
            if (to(m) == sq) return game.position().b[sq] != 0 || flag(m) == FLAG_EP;
        }
        return false;
    }

    /** True if the player owns a piece on the square that has at least one legal move. */
    public boolean canMoveFrom(int sq) {
        if (!isPlayersTurn()) return false;
        int pc = pieceAt(sq);
        if (pc == 0 || colorOf(pc) != cfg.playerColor) return false;
        return game.legalMovesFrom(sq).length > 0;
    }

    // ------------------------------------------------------------------
    // player input
    // ------------------------------------------------------------------

    public void onSquareTapped(int sq) {
        if (!isPlayersTurn() || aiThinking || isPromotionPending()) return;
        if (selected >= 0 && isTarget(sq)) {
            attemptMove(selected, sq);
            return;
        }
        int pc = pieceAt(sq);
        boolean own = pc != 0 && colorOf(pc) == cfg.playerColor;
        if (own && sq != selected) {
            select(sq);
        } else {
            deselect();
        }
    }

    private void select(int sq) {
        selected = sq;
        selectedMoves = game.legalMovesFrom(sq);
        listener.onSelectionChanged();
    }

    private void deselect() {
        if (selected < 0) return;
        selected = -1;
        selectedMoves = new int[0];
        listener.onSelectionChanged();
    }

    private void attemptMove(int from, int to) {
        Position p = game.position();
        if (p.isPromotionMove(from, to)) {
            if (autoQueen) {
                playPlayerMove(p.findLegalMove(from, to, QUEEN));
            } else {
                promoFrom = from;
                promoTo = to;
                listener.onPromotionRequested(from, to);
            }
            return;
        }
        playPlayerMove(p.findLegalMove(from, to, 0));
    }

    /** Completes a pending promotion with the chosen piece type (KNIGHT..QUEEN). */
    public void choosePromotion(int pieceType) {
        if (!isPromotionPending()) return;
        int from = promoFrom, to = promoTo;
        promoFrom = promoTo = -1;
        int m = game.position().findLegalMove(from, to, pieceType);
        if (m != 0) playPlayerMove(m);
    }

    public void cancelPromotion() {
        if (!isPromotionPending()) return;
        promoFrom = promoTo = -1;
        deselect();
    }

    private void playPlayerMove(int m) {
        if (m == 0) return;
        applyMove(m, true);
    }

    // ------------------------------------------------------------------
    // moves
    // ------------------------------------------------------------------

    private void applyMove(int m, boolean byPlayer) {
        Position p = game.position();
        int from = from(m), to = to(m);
        int piece = p.b[from];
        int cap = p.b[to];
        int capSq = cap != 0 ? to : -1;
        if (flag(m) == FLAG_EP) {
            capSq = p.side == WHITE ? to - 8 : to + 8;
            cap = p.b[capSq];
        }
        int rookFrom = -1, rookTo = -1;
        if (flag(m) == FLAG_CASTLE) {
            if (to > from) { rookFrom = from + 3; rookTo = from + 1; }
            else { rookFrom = from - 4; rookTo = from - 1; }
        }
        tick(); // charge elapsed time to the side that is moving
        if (!game.playMove(m)) return;
        selected = -1;
        selectedMoves = new int[0];

        Position q = game.position();
        Game.Result r = game.result();
        boolean mate = r == Game.Result.WHITE_WINS_MATE || r == Game.Result.BLACK_WINS_MATE;
        MoveInfo info = new MoveInfo(m, from, to, piece, cap, capSq, promo(m), rookFrom, rookTo,
                game.sanAt(game.moveCount() - 1), q.inCheck(), mate, byPlayer);
        if (clockRunning) lastTickMs = time.nowMs();
        listener.onMoveMade(info);
        listener.onStatusChanged();
        if (r != Game.Result.ONGOING) {
            finishGame();
        } else {
            requestAiIfNeeded();
        }
    }

    private void finishGame() {
        clockRunning = false;
        aiToken++;
        aiThinking = false;
        if (!overNotified) {
            overNotified = true;
            listener.onGameOver(game.result());
        }
    }

    // ------------------------------------------------------------------
    // computer
    // ------------------------------------------------------------------

    private void requestAiIfNeeded() {
        if (!started || isOver() || aiThinking || game.sideToMove() == cfg.playerColor) return;
        Game snapshot = Game.deserialize(game.serialize());
        if (snapshot == null) return;
        aiThinking = true;
        final int token = ++aiToken;
        listener.onStatusChanged();
        runner.search(snapshot, cfg.level, new AiRunner.Callback() {
            @Override public void onMove(int move) {
                onAiResult(token, move);
            }
        });
    }

    private void onAiResult(int token, int move) {
        if (token != aiToken || !aiThinking) return;
        aiThinking = false;
        if (isOver() || game.sideToMove() == cfg.playerColor) return;
        boolean legal = false;
        for (int m : game.position().legalMoves()) if (m == move) { legal = true; break; }
        if (!legal) {
            int[] all = game.position().legalMoves();
            if (all.length == 0) return;
            move = all[0]; // defensive: never leave the game stuck
        }
        applyMove(move, false);
    }

    // ------------------------------------------------------------------
    // undo / restart / resign
    // ------------------------------------------------------------------

    /**
     * How many half-moves "undo" takes back so that it is the player's turn afterwards:
     * 2 (computer reply + own move) on the player's turn, 1 while the computer is thinking
     * or after the player's final move. Never removes the computer's opening move.
     */
    private int undoPlies() {
        int n = game.sideToMove() == cfg.playerColor ? 2 : 1;
        return n > game.moveCount() ? 0 : n;
    }

    public boolean canUndo() {
        return undoPlies() > 0 && !isPromotionPending() && !flagFell;
    }

    public void undo() {
        int n = undoPlies();
        if (n == 0 || isPromotionPending() || flagFell) return;
        aiToken++;
        aiThinking = false;
        runner.cancel();
        game.undo(n);
        selected = -1;
        selectedMoves = new int[0];
        overNotified = false;
        listener.onPositionReset();
        listener.onStatusChanged();
        if (started && !clockRunning) {
            clockRunning = true;
            lastTickMs = time.nowMs();
        }
        requestAiIfNeeded();
    }

    public void restart() {
        aiToken++;
        aiThinking = false;
        runner.cancel();
        game = new Game();
        selected = -1;
        selectedMoves = new int[0];
        promoFrom = promoTo = -1;
        overNotified = false;
        flagFell = false;
        resetClocks();
        listener.onPositionReset();
        listener.onStatusChanged();
        listener.onClockChanged();
        clockRunning = false;
        started = true;
        resume();
    }

    public void resign() {
        if (isOver()) return;
        tick();
        aiToken++;
        aiThinking = false;
        runner.cancel();
        game.resign(cfg.playerColor);
        listener.onStatusChanged();
        finishGame();
    }

    // ------------------------------------------------------------------
    // clocks
    // ------------------------------------------------------------------

    /** Advances the running clock. Call a few times per second from the UI. */
    public void tick() {
        if (!clockRunning || isOver()) return;
        long now = time.nowMs();
        long delta = now - lastTickMs;
        lastTickMs = now;
        if (delta <= 0) return;
        int side = game.sideToMove();
        if (cfg.clockSeconds > 0) {
            clockMs[side] -= delta;
            if (clockMs[side] <= 0) {
                clockMs[side] = 0;
                flagFell = true;
                aiToken++;
                aiThinking = false;
                runner.cancel();
                game.loseOnTime(side);
                listener.onClockChanged();
                listener.onStatusChanged();
                finishGame();
                return;
            }
        } else {
            clockMs[side] += delta;
        }
        listener.onClockChanged();
    }

    // ------------------------------------------------------------------
    // save / restore
    // ------------------------------------------------------------------

    public String serialize() {
        tick();
        return "RC1\n"
                + "player=" + cfg.playerColor + "\n"
                + "level=" + cfg.level.id + "\n"
                + "clock=" + cfg.clockSeconds + "\n"
                + "w=" + clockMs[WHITE] + "\n"
                + "b=" + clockMs[BLACK] + "\n"
                + "game=" + game.serialize();
    }

    /** @return a restored controller (not yet started) or null if the data is invalid or the game is over. */
    public static GameController restore(String data, AiRunner runner, TimeSource time) {
        if (data == null || !data.startsWith("RC1\n")) return null;
        try {
            int player = -1, level = -1, clock = -1;
            long w = -1, b = -1;
            String gameStr = null;
            for (String line : data.substring(4).split("\n")) {
                int eq = line.indexOf('=');
                if (eq < 0) return null;
                String k = line.substring(0, eq), v = line.substring(eq + 1);
                switch (k) {
                    case "player": player = Integer.parseInt(v); break;
                    case "level": level = Integer.parseInt(v); break;
                    case "clock": clock = Integer.parseInt(v); break;
                    case "w": w = Long.parseLong(v); break;
                    case "b": b = Long.parseLong(v); break;
                    case "game": gameStr = v; break;
                    default: break;
                }
            }
            if ((player != WHITE && player != BLACK) || level < 0 || level > 2 || clock < 0
                    || w < 0 || b < 0 || gameStr == null) return null;
            Game g = Game.deserialize(gameStr);
            if (g == null || g.result() != Game.Result.ONGOING) return null;
            GameController c = new GameController(new GameConfig(player, AiLevel.fromId(level), clock), runner, time);
            c.game = g;
            c.clockMs[WHITE] = w;
            c.clockMs[BLACK] = b;
            return c;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
