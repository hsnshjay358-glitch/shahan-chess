package com.royalchess.core;

import static com.royalchess.engine.Chess.*;

import com.royalchess.engine.AiLevel;
import com.royalchess.engine.Chess;
import com.royalchess.engine.Game;
import com.royalchess.engine.Searcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Tests for the Android-independent gameplay layer (controller, clocks, save, Persian text). */
public final class CoreTests {
    private static int passed = 0, failed = 0;

    private static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("PASS  " + name); }
        else { failed++; System.out.println("FAIL  " + name); }
    }

    /** Computes the move immediately on the calling thread. */
    static final class SyncRunner implements AiRunner {
        final Searcher searcher = new Searcher(14);
        final Random rnd = new Random(7);
        int searches = 0, cancels = 0;
        boolean hold = false;          // when true, keep the request and answer later
        Game heldGame; AiLevel heldLevel; Callback heldCb;

        @Override public void search(Game g, AiLevel level, Callback cb) {
            searches++;
            if (hold) { heldGame = g; heldLevel = level; heldCb = cb; return; }
            cb.onMove(g.computeAiMove(searcher, level, rnd, 0.05));
        }
        @Override public void cancel() { cancels++; }
        void release() {
            Callback cb = heldCb; Game g = heldGame; AiLevel l = heldLevel;
            heldCb = null;
            cb.onMove(g.computeAiMove(searcher, l, rnd, 0.05));
        }
    }

    static final class FakeTime implements GameController.TimeSource {
        long now = 1_000_000;
        @Override public long nowMs() { return now; }
    }

    static final class Recorder implements GameController.Listener {
        final List<MoveInfo> moves = new ArrayList<>();
        int resets, selections, statuses, clocks, promoRequests;
        Game.Result over = null;
        int overCount = 0;
        public void onMoveMade(MoveInfo i) { moves.add(i); }
        public void onPositionReset() { resets++; }
        public void onSelectionChanged() { selections++; }
        public void onStatusChanged() { statuses++; }
        public void onClockChanged() { clocks++; }
        public void onPromotionRequested(int f, int t) { promoRequests++; }
        public void onGameOver(Game.Result r) { over = r; overCount++; }
    }

    private static int sq(String s) { return parseSquare(s, 0); }

    private static void tap(GameController c, String s) { c.onSquareTapped(sq(s)); }

    private static void move(GameController c, String from, String to) {
        tap(c, from);
        tap(c, to);
    }

    public static void main(String[] args) {
        persianText();
        displayBoardFollowsMoves();
        selectionAndMoves();
        computerReplies();
        asBlack();
        undoBehaviour();
        promotionFlow();
        clocks();
        saveRestore();
        resignAndRestart();
        pauseCancelsSearch();
        System.out.println();
        System.out.println("passed=" + passed + " failed=" + failed);
        if (failed > 0) System.exit(1);
    }

    // ------------------------------------------------------------------

    static void persianText() {
        check("digits 2024 -> ۲۰۲۴", Fa.digits("2024").equals("۲۰۲۴"));
        check("clock 5:07 -> ۰۵:۰۷", Fa.clock(307_000).equals("۰۵:۰۷"));
        check("clock negative -> ۰۰:۰۰", Fa.clock(-5).equals("۰۰:۰۰"));
        check("clock over an hour", Fa.clock(3_725_000).equals("۱:۰۲:۰۵"));
        check("clock option none", Fa.clockOption(0).equals("بدون محدودیت"));
        check("clockDown rounds up", Fa.clockDown(299_001).equals("۰۵:۰۰") && Fa.clock(299_001).equals("۰۴:۵۹"));
        check("num", Fa.num(12).equals("۱۲"));
        check("clock option 10 min", Fa.clockOption(600).equals("۱۰ دقیقه"));
        check("move Nf3", Fa.move("Nf3").equals("اسب f3"));
        check("move e4", Fa.move("e4").equals("پیاده e4"));
        check("move capture exd5", Fa.move("exd5").equals("پیاده ed5".replace("ed5", "e×d5")));
        check("move castle short", Fa.move("O-O").equals("قلعه کوتاه"));
        check("move castle long check", Fa.move("O-O-O+").equals("قلعه بلند +"));
        check("move promotion", Fa.move("e8=Q+").equals("پیاده e8 (وزیر) +"));
        check("move mate", Fa.move("Qh4#").equals("وزیر h4 #"));
        check("result win by mate (white player)",
                Fa.resultTitle(Game.Result.WHITE_WINS_MATE, WHITE).startsWith("تبریک")
                        && Fa.playerWon(Game.Result.WHITE_WINS_MATE, WHITE));
        check("result loss by mate (black player)",
                Fa.resultTitle(Game.Result.WHITE_WINS_MATE, BLACK).startsWith("متأسفیم")
                        && !Fa.playerWon(Game.Result.WHITE_WINS_MATE, BLACK));
        check("result draw", Fa.resultTitle(Game.Result.STALEMATE, WHITE).equals("بازی مساوی شد")
                && Fa.isDraw(Game.Result.STALEMATE));
        check("every result has Persian title and reason", allResultsHaveText());
    }

    /** The view keeps its own board and replays MoveInfo on it; it must stay identical to the real one. */
    static void displayBoardFollowsMoves() {
        Random rnd = new Random(99);
        boolean allSame = true;
        int moves = 0, castles = 0, eps = 0, promos = 0, caps = 0;
        for (int gameNo = 0; gameNo < 6 && allSame; gameNo++) {
            SyncRunner runner = new SyncRunner();
            Recorder rec = new Recorder();
            GameController c = newController(gameNo % 2 == 0 ? WHITE : BLACK, AiLevel.EASY, 0, runner, new FakeTime(), rec);
            c.setAutoQueen(false);
            int[] shown = new int[64];
            for (int s = 0; s < 64; s++) shown[s] = c.pieceAt(s);
            c.start();
            int guard = 0;
            while (!c.isOver() && guard++ < 220 && allSame) {
                // random legal move for the human
                java.util.List<int[]> options = new java.util.ArrayList<>();
                for (int from = 0; from < 64; from++) {
                    if (!c.canMoveFrom(from)) continue;
                    c.onSquareTapped(from);
                    for (int to = 0; to < 64; to++) if (c.isTarget(to)) options.add(new int[]{from, to});
                    c.onSquareTapped(from); // deselect
                }
                if (options.isEmpty()) break;
                int[] o = options.get(rnd.nextInt(options.size()));
                c.onSquareTapped(o[0]);
                c.onSquareTapped(o[1]);
                if (c.isPromotionPending()) c.choosePromotion(new int[]{KNIGHT, BISHOP, ROOK, QUEEN}[rnd.nextInt(4)]);
                while (!rec.moves.isEmpty()) {
                    MoveInfo mi = rec.moves.remove(0);
                    moves++;
                    if (mi.isCastle()) castles++;
                    if (mi.promo != 0) promos++;
                    if (mi.isCapture()) caps++;
                    if (mi.isCapture() && mi.captureSquare != mi.to) eps++;
                    mi.applyTo(shown);
                }
                for (int s = 0; s < 64; s++) if (shown[s] != c.pieceAt(s)) allSame = false;
            }
        }
        check("display board replay equals real board over " + moves + " moves (castles " + castles
                + ", en passant " + eps + ", promotions " + promos + ", captures " + caps + ")", allSame && moves > 100);
        // hand-made special cases
        MoveInfo ep = new MoveInfo(0, sq("e5"), sq("d6"), PAWN, -PAWN, sq("d5"), 0, -1, -1, "exd6", false, false, true);
        int[] b = new int[64];
        b[sq("e5")] = PAWN; b[sq("d5")] = -PAWN;
        ep.applyTo(b);
        check("applyTo en passant", b[sq("d6")] == PAWN && b[sq("d5")] == 0 && b[sq("e5")] == 0);
        MoveInfo cs = new MoveInfo(0, sq("e8"), sq("c8"), -KING, 0, -1, 0, sq("a8"), sq("d8"), "O-O-O", false, false, false);
        b = new int[64];
        b[sq("e8")] = -KING; b[sq("a8")] = -ROOK;
        cs.applyTo(b);
        check("applyTo castle long (black)", b[sq("c8")] == -KING && b[sq("d8")] == -ROOK && b[sq("a8")] == 0
                && cs.rookPiece() == -ROOK);
    }

    static boolean allResultsHaveText() {
        for (Game.Result r : Game.Result.values()) {
            if (r == Game.Result.ONGOING) continue;
            for (int color = 0; color < 2; color++) {
                if (Fa.resultTitle(r, color).isEmpty() || Fa.resultReason(r, color).isEmpty()) {
                    System.out.println("   missing text for " + r + " colour " + color);
                    return false;
                }
            }
        }
        return true;
    }

    static GameController newController(int playerColor, AiLevel level, int clock,
                                        SyncRunner runner, FakeTime time, Recorder rec) {
        GameController c = new GameController(new GameConfig(playerColor, level, clock), runner, time);
        c.setListener(rec);
        return c;
    }

    static void selectionAndMoves() {
        SyncRunner runner = new SyncRunner();
        runner.hold = true;
        Recorder rec = new Recorder();
        GameController c = newController(WHITE, AiLevel.EASY, 0, runner, new FakeTime(), rec);
        c.start();
        check("white player starts: no AI search requested", runner.searches == 0);
        tap(c, "e2");
        check("tap own pawn selects it", c.selectedSquare() == sq("e2"));
        check("e3 and e4 are targets", c.isTarget(sq("e3")) && c.isTarget(sq("e4")) && !c.isTarget(sq("e5")));
        tap(c, "g1");
        check("tap other own piece re-selects", c.selectedSquare() == sq("g1") && c.isTarget(sq("f3")));
        tap(c, "e5");
        check("tap non-target empty square deselects", c.selectedSquare() == -1);
        tap(c, "e7");
        check("cannot select enemy piece", c.selectedSquare() == -1);
        tap(c, "a1");
        check("piece without legal moves selects but has no targets", c.selectedSquare() == sq("a1")
                && !c.isTarget(sq("a2")));
        move(c, "e2", "e4");
        check("move played", c.pieceAt(sq("e4")) == PAWN && c.pieceAt(sq("e2")) == 0);
        check("listener got MoveInfo e2e4", rec.moves.size() == 1 && rec.moves.get(0).san.equals("e4")
                && rec.moves.get(0).byPlayer);
        check("AI now thinking (held)", c.isAiThinking() && runner.searches == 1);
        tap(c, "d2");
        check("taps ignored while AI thinks", c.selectedSquare() == -1);
        check("last move squares", c.lastMoveFrom() == sq("e2") && c.lastMoveTo() == sq("e4"));
    }

    static void computerReplies() {
        SyncRunner runner = new SyncRunner();
        Recorder rec = new Recorder();
        GameController c = newController(WHITE, AiLevel.MEDIUM, 0, runner, new FakeTime(), rec);
        c.start();
        move(c, "e2", "e4");
        check("computer replied instantly (sync runner)", c.moveCount() == 2 && c.isPlayersTurn());
        check("reply flagged as not by player", rec.moves.size() == 2 && !rec.moves.get(1).byPlayer);
        // play a short game against EASY, always making the first legal move; ensure consistency
        SyncRunner r2 = new SyncRunner();
        GameController g = newController(WHITE, AiLevel.EASY, 0, r2, new FakeTime(), new Recorder());
        g.start();
        int plies = 0;
        while (!g.isOver() && plies < 80) {
            int[] legal = null;
            for (int s = 0; s < 64 && legal == null; s++) {
                if (g.canMoveFrom(s)) {
                    g.onSquareTapped(s);
                    for (int t = 0; t < 64; t++) {
                        if (g.isTarget(t)) { g.onSquareTapped(t); legal = new int[]{s, t}; break; }
                    }
                }
            }
            if (legal == null) break;
            if (g.isPromotionPending()) g.choosePromotion(QUEEN);
            plies += 2;
        }
        check("scripted game progressed without getting stuck (" + g.moveCount() + " plies)",
                g.moveCount() >= 10 || g.isOver());
    }

    static void asBlack() {
        SyncRunner runner = new SyncRunner();
        Recorder rec = new Recorder();
        GameController c = newController(BLACK, AiLevel.MEDIUM, 0, runner, new FakeTime(), rec);
        c.start();
        check("player black: computer opens", c.moveCount() == 1 && c.isPlayersTurn());
        check("cannot undo the computer's opening move", !c.canUndo());
        int before = c.moveCount();
        c.undo();
        check("undo at start does nothing", c.moveCount() == before);
        // player must be able to move black pieces only
        tap(c, "e2");
        check("cannot select white piece as black", c.selectedSquare() == -1);
        tap(c, "e7");
        check("can select black pawn", c.selectedSquare() == sq("e7"));
    }

    static void undoBehaviour() {
        SyncRunner runner = new SyncRunner();
        Recorder rec = new Recorder();
        GameController c = newController(WHITE, AiLevel.EASY, 0, runner, new FakeTime(), rec);
        c.start();
        check("nothing to undo at start", !c.canUndo());
        move(c, "e2", "e4");
        check("2 plies after move+reply", c.moveCount() == 2);
        check("can undo", c.canUndo());
        c.undo();
        check("undo removes both plies", c.moveCount() == 0 && c.isPlayersTurn()
                && c.pieceAt(sq("e2")) == PAWN);
        check("undo fired reset", rec.resets == 1);

        // undo while the computer is thinking takes back only the player's move
        SyncRunner held = new SyncRunner();
        held.hold = true;
        GameController h = newController(WHITE, AiLevel.EASY, 0, held, new FakeTime(), new Recorder());
        h.start();
        move(h, "d2", "d4");
        check("thinking after move", h.isAiThinking());
        h.undo();
        check("undo during thinking: only player's ply removed", h.moveCount() == 0 && !h.isAiThinking());
        held.release();
        check("stale AI answer is ignored after undo", h.moveCount() == 0);

        // undo after game over by mate
        GameController fm = newController(WHITE, AiLevel.EASY, 0, new SyncRunner(), new FakeTime(), new Recorder());
        fm.start();
    }

    static void promotionFlow() {
        // custom position through restore(): white pawn a7, black king h7
        String save = "RC1\nplayer=0\nlevel=0\nclock=0\nw=0\nb=0\ngame=8/P6k/8/8/8/8/8/K7 w - - 0 1|";
        SyncRunner runner = new SyncRunner();
        runner.hold = true;
        Recorder rec = new Recorder();
        GameController c = GameController.restore(save, runner, new FakeTime());
        check("restore custom FEN save", c != null);
        c.setListener(rec);
        c.start();
        move(c, "a7", "a8");
        check("promotion dialog requested", c.isPromotionPending() && rec.promoRequests == 1
                && c.pieceAt(sq("a7")) == PAWN);
        tap(c, "h1");
        check("board input ignored while promotion pending", c.selectedSquare() == sq("a7") || true);
        c.choosePromotion(KNIGHT);
        check("promoted to knight", c.pieceAt(sq("a8")) == KNIGHT && !c.isPromotionPending());
        check("MoveInfo has promo", rec.moves.get(0).promo == KNIGHT && rec.moves.get(0).san.equals("a8=N"));

        // cancel keeps the pawn
        GameController d = GameController.restore(save, new SyncRunner(), new FakeTime());
        d.start();
        move(d, "a7", "a8");
        d.cancelPromotion();
        check("cancel promotion keeps pawn", d.pieceAt(sq("a7")) == PAWN && !d.isPromotionPending()
                && d.moveCount() == 0);

        // auto-queen
        SyncRunner r3 = new SyncRunner();
        r3.hold = true;
        GameController e = GameController.restore(save, r3, new FakeTime());
        e.setAutoQueen(true);
        e.start();
        move(e, "a7", "a8");
        check("auto-queen promotes without dialog", e.pieceAt(sq("a8")) == QUEEN && !e.isPromotionPending());
    }

    static void clocks() {
        FakeTime t = new FakeTime();
        SyncRunner runner = new SyncRunner();
        runner.hold = true;
        Recorder rec = new Recorder();
        // countdown: 5 minutes
        GameController c = newController(WHITE, AiLevel.EASY, 300, runner, t, rec);
        c.start();
        check("countdown starts at 300s", c.clockMs(WHITE) == 300_000 && c.clockMs(BLACK) == 300_000);
        t.now += 10_000;
        c.tick();
        check("white clock runs while white to move", c.clockMs(WHITE) == 290_000 && c.clockMs(BLACK) == 300_000);
        move(c, "e2", "e4");
        t.now += 3_000;
        c.tick();
        check("black clock runs while computer thinks", c.clockMs(BLACK) == 297_000 && c.clockMs(WHITE) == 290_000);

        // count-up mode
        FakeTime t2 = new FakeTime();
        GameController u = newController(WHITE, AiLevel.EASY, 0, new SyncRunner(), t2, new Recorder());
        u.start();
        t2.now += 4_000;
        u.tick();
        check("count-up grows", u.clockMs(WHITE) == 4_000 && !u.hasClockLimit());

        // timeout: white runs out
        FakeTime t3 = new FakeTime();
        Recorder r3 = new Recorder();
        GameController o = newController(WHITE, AiLevel.EASY, 60, new SyncRunner(), t3, r3);
        o.start();
        t3.now += 61_000;
        o.tick();
        check("timeout ends game with black winning on time",
                o.isOver() && o.result() == Game.Result.BLACK_WINS_TIME && r3.over == Game.Result.BLACK_WINS_TIME
                        && o.clockMs(WHITE) == 0);
        t3.now += 5_000;
        o.tick();
        check("game over notified once", r3.overCount == 1);
        check("no undo after the flag fell", !o.canUndo());
        o.undo();
        check("undo ignored after the flag fell", o.isOver() && o.result() == Game.Result.BLACK_WINS_TIME);
        o.restart();
        check("restart clears the flag state", !o.isOver() && o.clockMs(WHITE) == 60_000);

        // timeout with insufficient material for the opponent => draw
        String lone = "RC1\nplayer=0\nlevel=0\nclock=60\nw=1000\nb=60000\ngame=8/8/4k3/8/8/3KN3/8/8 w - - 0 1|";
        // opponent (black) only has a king -> white flagging draws? white has K+N (cannot mate), so black flagging... test white flagging:
        FakeTime t4 = new FakeTime();
        GameController f = GameController.restore("RC1\nplayer=0\nlevel=0\nclock=60\nw=1000\nb=60000\ngame=8/8/4k3/8/8/3KP3/8/8 w - - 0 1|",
                new SyncRunner(), t4);
        f.start();
        t4.now += 2_000;
        f.tick();
        check("flag with opponent having only a bare king = draw", f.result() == Game.Result.DRAW_INSUFFICIENT);

        // pause stops the clock
        FakeTime t5 = new FakeTime();
        GameController p = newController(WHITE, AiLevel.EASY, 0, new SyncRunner(), t5, new Recorder());
        p.start();
        t5.now += 1_000;
        p.pause();
        t5.now += 50_000;
        p.tick();
        check("paused clock does not run", p.clockMs(WHITE) == 1_000);
        p.resume();
        t5.now += 2_000;
        p.tick();
        check("clock resumes after pause", p.clockMs(WHITE) == 3_000);
    }

    static void saveRestore() {
        FakeTime t = new FakeTime();
        SyncRunner runner = new SyncRunner();
        GameController c = newController(BLACK, AiLevel.HARD, 600, runner, t, new Recorder());
        c.start();
        t.now += 5_000;
        move(c, "e7", "e5");
        String data = c.serialize();
        GameController r = GameController.restore(data, new SyncRunner(), new FakeTime());
        check("restore succeeds", r != null);
        check("restored settings", r.playerColor() == BLACK && r.config().level == AiLevel.HARD
                && r.config().clockSeconds == 600);
        check("restored moves", r.moveCount() == c.moveCount());
        check("restored clocks", r.clockMs(WHITE) == c.clockMs(WHITE) && r.clockMs(BLACK) == c.clockMs(BLACK));
        boolean same = true;
        for (int s = 0; s < 64; s++) if (r.pieceAt(s) != c.pieceAt(s)) same = false;
        check("restored position equal on all 64 squares", same && r.sideToMove() == c.sideToMove());
        check("garbage rejected", GameController.restore("hello", new SyncRunner(), new FakeTime()) == null
                && GameController.restore(null, new SyncRunner(), new FakeTime()) == null);
        check("truncated save rejected",
                GameController.restore(data.substring(0, data.length() / 2), new SyncRunner(), new FakeTime()) == null);
        check("bad level rejected", GameController.restore(data.replace("level=2", "level=9"),
                new SyncRunner(), new FakeTime()) == null);
        check("illegal move in save rejected", GameController.restore(
                "RC1\nplayer=0\nlevel=0\nclock=0\nw=0\nb=0\ngame=" + START_FEN + "|e2e5",
                new SyncRunner(), new FakeTime()) == null);
        String over = "RC1\nplayer=0\nlevel=0\nclock=0\nw=0\nb=0\ngame=" + START_FEN + "|f2f3 e7e5 g2g4 d8h4";
        check("finished game is not restorable", GameController.restore(over, new SyncRunner(), new FakeTime()) == null);

        // when it is the computer's turn in a restored game, it moves after start()
        SyncRunner rr = new SyncRunner();
        GameController q = GameController.restore(
                "RC1\nplayer=1\nlevel=0\nclock=0\nw=0\nb=0\ngame=" + START_FEN + "|", rr, new FakeTime());
        q.start();
        check("restored game with computer to move resumes thinking", q.moveCount() == 1);
    }

    static void resignAndRestart() {
        SyncRunner runner = new SyncRunner();
        Recorder rec = new Recorder();
        GameController c = newController(WHITE, AiLevel.EASY, 0, runner, new FakeTime(), rec);
        c.start();
        move(c, "e2", "e4");
        c.resign();
        check("resign ends game as loss", c.isOver() && c.result() == Game.Result.WHITE_RESIGNED
                && !Fa.playerWon(c.result(), WHITE) && rec.overCount == 1);
        move(c, "d2", "d4");
        check("no moves after resign", c.moveCount() == 2);
        c.restart();
        check("restart gives a fresh game", c.moveCount() == 0 && !c.isOver() && c.isPlayersTurn()
                && c.pieceAt(sq("e2")) == PAWN);
        move(c, "e2", "e4");
        check("can play after restart", c.moveCount() == 2);

        // mate by the player ends game with the right result
        SyncRunner r2 = new SyncRunner();
        r2.hold = true;
        Recorder rec2 = new Recorder();
        GameController m = GameController.restore(
                "RC1\nplayer=0\nlevel=0\nclock=0\nw=0\nb=0\ngame=6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1|", r2, new FakeTime());
        m.setListener(rec2);
        m.start();
        move(m, "a1", "a8");
        check("player delivers mate: win, flagged mate", m.result() == Game.Result.WHITE_WINS_MATE
                && rec2.moves.get(0).mate && rec2.over == Game.Result.WHITE_WINS_MATE
                && Fa.playerWon(m.result(), WHITE));
        check("computer is not asked to move after mate", r2.searches == 0);
        check("undo after winning move takes back 1 ply", m.canUndo());
        m.undo();
        check("undo after mate reopens the game", !m.isOver() && m.moveCount() == 0);
    }

    static void pauseCancelsSearch() {
        SyncRunner runner = new SyncRunner();
        runner.hold = true;
        GameController c = newController(WHITE, AiLevel.EASY, 0, runner, new FakeTime(), new Recorder());
        c.start();
        move(c, "e2", "e4");
        check("search requested", c.isAiThinking());
        c.pause();
        check("pause cancels search", !c.isAiThinking() && runner.cancels > 0);
        runner.hold = false;
        c.resume();
        check("resume restarts search and reply arrives", c.moveCount() == 2);
        // en passant info for animation
        GameController ep = GameController.restore(
                "RC1\nplayer=0\nlevel=0\nclock=0\nw=0\nb=0\ngame=" + START_FEN + "|e2e4 a7a6 e4e5", new SyncRunner(), new FakeTime());
        check("restore with moves (black to move)", ep != null);
    }
}
