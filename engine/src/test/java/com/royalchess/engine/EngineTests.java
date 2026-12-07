package com.royalchess.engine;

import static com.royalchess.engine.Chess.*;

import java.util.Random;

/** Dependency-free test runner (no JUnit needed, so it runs offline). */
public final class EngineTests {
    private static int passed = 0, failed = 0;

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }

    private static void perft(String name, String fen, int depth, long expected) {
        long t = System.nanoTime();
        long got = Position.fromFen(fen).perft(depth);
        long ms = (System.nanoTime() - t) / 1_000_000;
        check(name + " depth " + depth + " = " + expected + " (got " + got + ", " + ms + "ms)", got == expected);
    }

    private static Game play(String... coords) {
        Game g = new Game();
        for (String c : coords) {
            int from = parseSquare(c, 0), to = parseSquare(c, 2);
            int promo = c.length() > 4 ? "?nbrq".indexOf(c.charAt(4)) : 0;
            if (!g.play(from, to, promo)) throw new IllegalStateException("illegal: " + c);
        }
        return g;
    }

    public static void main(String[] args) {
        // ---- perft: the standard rules-correctness suite ----
        perft("startpos", START_FEN, 1, 20);
        perft("startpos", START_FEN, 2, 400);
        perft("startpos", START_FEN, 3, 8902);
        perft("startpos", START_FEN, 4, 197281);
        perft("startpos", START_FEN, 5, 4865609);
        String kiwipete = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
        perft("kiwipete", kiwipete, 1, 48);
        perft("kiwipete", kiwipete, 2, 2039);
        perft("kiwipete", kiwipete, 3, 97862);
        perft("kiwipete", kiwipete, 4, 4085603);
        String pos3 = "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1";
        perft("pos3 (ep/pins)", pos3, 1, 14);
        perft("pos3 (ep/pins)", pos3, 3, 2812);
        perft("pos3 (ep/pins)", pos3, 5, 674624);
        String pos4 = "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1";
        perft("pos4 (promo/castle)", pos4, 1, 6);
        perft("pos4 (promo/castle)", pos4, 3, 9467);
        perft("pos4 (promo/castle)", pos4, 4, 422333);
        String pos5 = "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8";
        perft("pos5", pos5, 1, 44);
        perft("pos5", pos5, 3, 62379);
        perft("pos5", pos5, 4, 2103487);
        String pos6 = "r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10";
        perft("pos6", pos6, 1, 46);
        perft("pos6", pos6, 3, 89890);
        perft("pos6", pos6, 4, 3894594);

        // ---- FEN round trip ----
        check("FEN round trip startpos", Position.startPos().toFen().equals(START_FEN));
        check("FEN round trip kiwipete", Position.fromFen(kiwipete).toFen().equals(kiwipete));

        // ---- game end conditions ----
        Game fools = play("f2f3", "e7e5", "g2g4", "d8h4");
        check("fool's mate = black wins by mate", fools.result() == Game.Result.BLACK_WINS_MATE);
        check("no moves after mate", !fools.play(parseSquare("a2", 0), parseSquare("a3", 0), 0));

        Game stale = new Game("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
        check("stalemate detected", stale.result() == Game.Result.STALEMATE);

        Game kk = new Game("8/8/4k3/8/8/3K4/8/8 w - - 0 1");
        check("K vs K insufficient", kk.result() == Game.Result.DRAW_INSUFFICIENT);
        Game kbk = new Game("8/8/4k3/8/8/3KB3/8/8 w - - 0 1");
        check("K+B vs K insufficient", kbk.result() == Game.Result.DRAW_INSUFFICIENT);
        Game knk = new Game("8/8/4k3/8/8/3KN3/8/8 w - - 0 1");
        check("K+N vs K insufficient", knk.result() == Game.Result.DRAW_INSUFFICIENT);
        Game krk = new Game("8/8/4k3/8/8/3KR3/8/8 w - - 0 1");
        check("K+R vs K NOT insufficient", krk.result() == Game.Result.ONGOING);
        Game kpk = new Game("8/8/4k3/8/8/3KP3/8/8 w - - 0 1");
        check("K+P vs K NOT insufficient", kpk.result() == Game.Result.ONGOING);
        Game bb = new Game("8/8/4k3/8/8/2BKB3/8/8 w - - 0 1"); // c3 dark, e3 dark? verify below
        boolean sameColour = ((file(parseSquare("c3", 0)) + rank(parseSquare("c3", 0))) & 1)
                == ((file(parseSquare("e3", 0)) + rank(parseSquare("e3", 0))) & 1);
        check("K+B+B same colour insufficient (squares same colour: " + sameColour + ")",
                sameColour && bb.result() == Game.Result.DRAW_INSUFFICIENT);

        Game fifty = new Game("8/8/4k3/8/8/3KR3/8/8 w - - 100 80");
        check("fifty-move rule", fifty.result() == Game.Result.DRAW_FIFTY);
        Game fifty99 = new Game("8/8/4k3/8/8/3KR3/8/8 w - - 99 80");
        check("fifty-move not yet at 99", fifty99.result() == Game.Result.ONGOING);

        Game rep = play("g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1", "f6g8");
        check("threefold repetition", rep.result() == Game.Result.DRAW_REPETITION);
        Game rep2 = play("g1f3", "g8f6", "f3g1", "f6g8");
        check("twofold is not a draw", rep2.result() == Game.Result.ONGOING);

        // ---- castling rules ----
        Position cp = Position.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        check("castle both sides available", countCastles(cp) == 2);
        Position cpAttacked = Position.fromFen("r3k2r/8/8/8/8/5r2/8/R3K2R w KQkq - 0 1");
        check("cannot castle kingside through attacked f1", countCastleTo(cpAttacked, 6) == 0);
        check("can still castle queenside", countCastleTo(cpAttacked, 2) == 1);
        Position cpCheck = Position.fromFen("r3k2r/8/8/8/8/4r3/8/R3K2R w KQkq - 0 1");
        check("cannot castle out of check", countCastles(cpCheck) == 0);
        Position cpBlocked = Position.fromFen("r3k2r/8/8/8/8/8/8/RN2K2R w KQkq - 0 1");
        check("cannot castle queenside with b1 occupied", countCastleTo(cpBlocked, 2) == 0);
        Position cpRookAttackedB = Position.fromFen("r3k2r/8/8/8/8/1r6/8/R3K2R w KQkq - 0 1");
        check("queenside castle allowed when only b1 attacked", countCastleTo(cpRookAttackedB, 2) == 1);
        Game gc = new Game("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        gc.play(4, 6, 0);
        check("castle moves rook", gc.position().b[5] == ROOK && gc.position().b[6] == KING && gc.position().b[7] == 0);
        check("castle SAN O-O", gc.sanAt(0).equals("O-O"));
        Game gr = new Game("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        gr.play(7, 6, 0); // rook h1-g1
        gr.play(60, 59, 0); // black king moves
        gr.play(6, 7, 0); // rook back
        gr.play(59, 60, 0);
        check("rights lost after rook moved", countCastleTo(gr.position(), 6) == 0
                && countCastleTo(gr.position(), 2) == 1);

        // ---- en passant ----
        Game ep = play("e2e4", "a7a6", "e4e5", "d7d5");
        int[] epMoves = ep.legalMovesFrom(parseSquare("e5", 0));
        boolean hasEp = false;
        for (int m : epMoves) if (flag(m) == FLAG_EP && to(m) == parseSquare("d6", 0)) hasEp = true;
        check("en passant available right after double push", hasEp);
        ep.play(parseSquare("e5", 0), parseSquare("d6", 0), 0);
        check("en passant removes captured pawn", ep.position().b[parseSquare("d5", 0)] == 0
                && ep.position().b[parseSquare("d6", 0)] == PAWN);
        check("en passant SAN exd6", ep.sanAt(4).equals("exd6"));
        Game ep2 = play("e2e4", "a7a6", "e4e5", "d7d5", "h2h3", "a6a5");
        boolean stillEp = false;
        for (int m : ep2.legalMovesFrom(parseSquare("e5", 0))) if (flag(m) == FLAG_EP) stillEp = true;
        check("en passant expires after one move", !stillEp);
        // en passant that would expose own king is illegal
        Position epPin = Position.fromFen("8/8/8/KPp4r/8/8/8/7k w - c6 0 1");
        boolean pinnedEp = false;
        for (int m : epPin.legalMoves()) if (flag(m) == FLAG_EP) pinnedEp = true;
        check("en passant illegal when it exposes king on the rank", !pinnedEp);

        // ---- promotion ----
        Position pp = Position.fromFen("8/P6k/8/8/8/8/8/K7 w - - 0 1");
        int promos = 0;
        for (int m : pp.legalMoves()) if (promo(m) != 0) promos++;
        check("four promotion choices", promos == 4);
        Game pg = new Game("8/P6k/8/8/8/8/8/K7 w - - 0 1");
        pg.play(parseSquare("a7", 0), parseSquare("a8", 0), KNIGHT);
        check("underpromotion to knight", pg.position().b[parseSquare("a8", 0)] == KNIGHT);
        check("promotion SAN a8=N", pg.sanAt(0).equals("a8=N"));
        Game pq = new Game("8/P6k/8/8/8/8/8/K7 w - - 0 1");
        pq.play(parseSquare("a7", 0), parseSquare("a8", 0), 0);
        check("default promotion is queen", pq.position().b[parseSquare("a8", 0)] == QUEEN);

        // ---- illegal moves rejected ----
        Game il = new Game();
        check("reject pawn three squares", !il.play(parseSquare("e2", 0), parseSquare("e5", 0), 0));
        check("reject moving opponent piece", !il.play(parseSquare("e7", 0), parseSquare("e5", 0), 0));
        check("reject bishop through pawn", !il.play(parseSquare("f1", 0), parseSquare("c4", 0), 0));
        Position pinned = Position.fromFen("4k3/8/8/8/8/8/4r3/4K2R w - - 0 1");
        check("king cannot step into check", pinned.findLegalMove(parseSquare("e1", 0), parseSquare("d2", 0), 0) == 0);
        Position pin2 = Position.fromFen("4r1k1/8/8/8/8/8/4N3/4K3 w - - 0 1");
        check("pinned knight cannot move", pin2.findLegalMove(parseSquare("e2", 0), parseSquare("c3", 0), 0) == 0);

        // ---- undo ----
        Game u = play("e2e4", "e7e5", "g1f3", "b8c6");
        String before = u.position().toFen();
        u.play(parseSquare("f1", 0), parseSquare("b5", 0), 0);
        u.undo(1);
        check("undo restores FEN", u.position().toFen().equals(before));
        u.undo(2);
        check("undo 2 plies", u.moveCount() == 2);
        Game uc = new Game("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        String fen0 = uc.position().toFen();
        uc.play(4, 6, 0);
        uc.undo(1);
        check("undo castling restores rights and rook", uc.position().toFen().equals(fen0));

        // ---- save / load ----
        Game sv = play("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6");
        Game ld = Game.deserialize(sv.serialize());
        check("save/load round trip", ld != null && ld.position().toFen().equals(sv.position().toFen())
                && ld.moveCount() == 6);
        check("corrupt save rejected", Game.deserialize("garbage") == null
                && Game.deserialize(START_FEN + "|e2e5") == null);
        Game svp = new Game("8/P6k/8/8/8/8/8/K7 w - - 0 1");
        svp.play(parseSquare("a7", 0), parseSquare("a8", 0), ROOK);
        Game ldp = Game.deserialize(svp.serialize());
        check("save/load keeps promotion piece", ldp != null && ldp.position().b[parseSquare("a8", 0)] == ROOK);

        // ---- SAN ----
        Game san = play("e2e4", "e7e5", "g1f3", "b8c6", "f1b5");
        check("SAN Nf3", san.sanAt(2).equals("Nf3"));
        check("SAN Bb5", san.sanAt(4).equals("Bb5"));
        Game sanDis = new Game("4k3/8/8/8/8/8/K7/R6R w - - 0 1");
        sanDis.play(parseSquare("a1", 0), parseSquare("d1", 0), 0);
        check("SAN disambiguation by file Rad1", sanDis.sanAt(0).equals("Rad1"));
        Game sanNoDis = new Game("4k3/8/8/8/8/8/8/R3K2R w - - 0 1");
        sanNoDis.play(parseSquare("a1", 0), parseSquare("d1", 0), 0);
        check("SAN no disambiguation when king blocks other rook (Rd1)", sanNoDis.sanAt(0).equals("Rd1"));
        Game sanRank = new Game("4k3/8/8/R7/8/8/7K/R7 w - - 0 1");
        boolean playedRank = sanRank.play(parseSquare("a1", 0), parseSquare("a3", 0), 0);
        check("SAN disambiguation by rank R1a3", playedRank && sanRank.sanAt(0).equals("R1a3"));
        check("SAN fool's mate ends with #", fools.sanAt(3).equals("Qh4#"));

        // ---- captured pieces ----
        Game cap = play("e2e4", "d7d5", "e4d5");
        check("captured pawn counted for white", cap.capturedBy(WHITE)[PAWN] == 1);

        // ---- opening book ----
        check("opening book parsed lines (" + OpeningBook.lineCount() + ")", OpeningBook.lineCount() >= 20);

        // ---- AI ----
        aiTests();

        System.out.println();
        System.out.println("passed=" + passed + " failed=" + failed);
        if (failed > 0) System.exit(1);
    }

    private static int countCastles(Position p) {
        int c = 0;
        for (int m : p.legalMoves()) if (flag(m) == FLAG_CASTLE) c++;
        return c;
    }

    private static int countCastleTo(Position p, int to) {
        int c = 0;
        for (int m : p.legalMoves()) if (flag(m) == FLAG_CASTLE && to(m) == to) c++;
        return c;
    }

    private static void aiTests() {
        Random rnd = new Random(42);
        Searcher s = new Searcher(AiLevel.HARD.ttBits);
        double scale = 1.0;

        // mate in one: Qh5# style - back rank
        Position mate1 = Position.fromFen("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1");
        int m = s.findBestMove(mate1, AiLevel.HARD, rnd, scale);
        check("HARD finds back-rank mate in 1 (Ra8#)", Chess.toCoordinate(m).equals("a1a8"));

        // mate in two (classic): white to move
        Position mate2 = Position.fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4");
        m = s.findBestMove(mate2, AiLevel.HARD, rnd, scale);
        check("HARD plays Qxf7# (scholar's mate)", Chess.toCoordinate(m).equals("h5f7"));

        // wins hanging queen
        Position hang = Position.fromFen("4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1");
        m = s.findBestMove(hang, AiLevel.MEDIUM, rnd, scale);
        check("MEDIUM captures hanging queen (Rxd5)", Chess.toCoordinate(m).equals("d1d5"));
        hang = Position.fromFen("4k3/8/8/3q4/8/8/8/3RK3 w - - 0 1");
        m = s.findBestMove(hang, AiLevel.HARD, rnd, scale);
        check("HARD captures hanging queen (Rxd5)", Chess.toCoordinate(m).equals("d1d5"));

        // avoids stalemate when winning
        Position avoid = Position.fromFen("7k/8/6K1/8/8/8/8/5Q2 w - - 0 1");
        m = s.findBestMove(avoid, AiLevel.HARD, rnd, scale);
        Position after = avoid.copy();
        after.makeMove(m);
        check("HARD does not stalemate in won position (" + Chess.toCoordinate(m) + ")",
                after.status() != Position.Status.STALEMATE);

        // legality over many random self-play plies, all levels
        for (AiLevel lvl : AiLevel.values()) {
            Game g = new Game();
            Searcher sx = new Searcher(lvl.ttBits);
            boolean allLegal = true;
            int plies = 0;
            while (g.result() == Game.Result.ONGOING && plies < 60) {
                int mv = g.computeAiMove(sx, lvl, rnd, 0.12);
                if (mv == 0 || !g.playMove(mv)) { allLegal = false; break; }
                plies++;
            }
            check(lvl + " self-play " + plies + " plies, every move legal", allLegal);
        }

        // strength ordering: HARD should beat EASY as both colours
        int hardPoints = 0;
        for (int game = 0; game < 4; game++) {
            boolean hardWhite = game % 2 == 0;
            Game g = new Game();
            Searcher sh = new Searcher(AiLevel.HARD.ttBits);
            Searcher se = new Searcher(AiLevel.EASY.ttBits);
            int plies = 0;
            while (g.result() == Game.Result.ONGOING && plies < 160) {
                boolean hardToMove = (g.sideToMove() == WHITE) == hardWhite;
                int mv = hardToMove
                        ? g.computeAiMove(sh, AiLevel.HARD, rnd, 0.12)
                        : g.computeAiMove(se, AiLevel.EASY, rnd, 0.12);
                if (mv == 0) break;
                g.playMove(mv);
                plies++;
            }
            Game.Result r = g.result();
            if (r == Game.Result.WHITE_WINS_MATE && hardWhite) hardPoints += 2;
            else if (r == Game.Result.BLACK_WINS_MATE && !hardWhite) hardPoints += 2;
            else if (r == Game.Result.ONGOING || r == Game.Result.STALEMATE
                    || r == Game.Result.DRAW_FIFTY || r == Game.Result.DRAW_REPETITION
                    || r == Game.Result.DRAW_INSUFFICIENT) hardPoints += 1;
            System.out.println("   game " + (game + 1) + ": hard=" + (hardWhite ? "white" : "black")
                    + " result=" + r + " plies=" + plies);
        }
        check("HARD scores >= 5/8 against EASY (got " + hardPoints + "/8)", hardPoints >= 5);

        // time limit respected
        Searcher st = new Searcher(AiLevel.HARD.ttBits);
        Position mid = Position.fromFen("r1bq1rk1/pp2bppp/2n1pn2/2pp4/3P1B2/2PBPN2/PP1N1PPP/R2Q1RK1 w - - 0 9");
        long t0 = System.nanoTime();
        st.findBestMove(mid, AiLevel.HARD, rnd, 1.0);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        check("HARD respects time budget (" + ms + "ms <= 3500ms), depth " + st.lastDepth, ms <= 3500);
    }
}
