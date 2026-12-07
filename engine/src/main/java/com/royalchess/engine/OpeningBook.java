package com.royalchess.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tiny built-in opening book (main lines in coordinate notation). Gives the
 * medium and hard levels varied, sensible openings without any external file.
 */
public final class OpeningBook {
    private OpeningBook() {}

    private static final String[] LINES = {
            // Open games / Ruy Lopez / Italian
            "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6 c2c3 e8g8",
            "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3 d7d6 e1g1 e8g8",
            "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8c5 c2c3 d7d6 e1g1 e8g8",
            "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 g8f6 d4c6 b7c6 e4e5 d8e7",
            "e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4 d2d4 d6d5 f1d3 f8e7 e1g1 b8c6",
            "e2e4 e7e5 b1c3 g8f6 f1c4 f6e4 c3e4 d7d5 c4d3 d5e4 d3e4 d8d4",
            // Sicilian
            "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5 d4b3 c8e6",
            "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g8f6 b1c3 d7d6 c1g5 e7e6 d1d2 a7a6",
            "e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 a7a6 f1d3 g8f6 e1g1 d8c7",
            "e2e4 c7c5 c2c3 d7d5 e4d5 d8d5 d2d4 g8f6 g1f3 c8g4 f1e2 e7e6",
            // French / Caro-Kann / Scandinavian
            "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6 c1g5 f8e7 e4e5 f6d7 g5e7 d8e7",
            "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3 b8c6 g1f3 d8b6 a2a3 c5c4",
            "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5 e4g3 f5g6 h2h4 h7h6 g1f3 b8d7",
            "e2e4 c7c6 d2d4 d7d5 e4e5 c8f5 g1f3 e7e6 f1e2 c6c5 e1g1 b8c6",
            "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 g8f6 g1f3 c7c6 f1c4 c8f5",
            // Queen's Gambit / Slav / Nimzo / QID / KID / Grunfeld
            "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3 e8g8 g1f3 b8d7 a1c1 c7c6",
            "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 d5c4 a2a4 c8f5 e2e3 e7e6 f1c4 f8b4",
            "d2d4 d7d5 c2c4 d5c4 g1f3 g8f6 e2e3 e7e6 f1c4 c7c5 e1g1 a7a6 d1e2 b7b5",
            "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 e2e3 e8g8 f1d3 d7d5 g1f3 c7c5 e1g1 b8c6",
            "d2d4 g8f6 c2c4 e7e6 g1f3 b7b6 g2g3 c8b7 f1g2 f8e7 e1g1 e8g8 b1c3 f6e4",
            "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8 f1e2 e7e5 e1g1 b8c6",
            "d2d4 g8f6 c2c4 g7g6 b1c3 d7d5 c4d5 f6d5 e2e4 d5c3 b2c3 f8g7 g1f3 c7c5",
            "d2d4 d7d5 g1f3 g8f6 c1f4 e7e6 e2e3 c7c5 c2c3 b8c6 b1d2 f8d6 f4g3 e8g8",
            // English / Reti / flank
            "c2c4 e7e5 b1c3 g8f6 g1f3 b8c6 g2g3 d7d5 c4d5 f6d5 f1g2 d5b6 e1g1 f8e7",
            "c2c4 g8f6 b1c3 e7e6 g1f3 d7d5 d2d4 f8e7 c1g5 e8g8 e2e3 h7h6 g5h4 b7b6",
            "g1f3 d7d5 g2g3 g8f6 f1g2 e7e6 e1g1 f8e7 d2d4 e8g8 c2c4 d5c4 d1c2 b7b5",
            "g1f3 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 d2d4 e8g8 f1e2 e7e5 e1g1 b8c6"
    };

    private static final List<int[]> PARSED = new ArrayList<>();

    static {
        for (String line : LINES) {
            String[] toks = line.split(" ");
            int[] moves = new int[toks.length];
            Position p = Position.startPos();
            boolean ok = true;
            for (int i = 0; i < toks.length; i++) {
                int from = Chess.parseSquare(toks[i], 0);
                int to = Chess.parseSquare(toks[i], 2);
                int promo = Chess.promoFromMove(toks[i]);
                int m = p.findLegalMove(from, to, promo);
                if (m == 0) { ok = false; break; }
                moves[i] = m;
                p.makeMove(m);
            }
            // lines that fail to replay legally are dropped rather than trusted
            if (ok) PARSED.add(moves);
        }
    }

    /** Number of lines that were parsed and verified legal. */
    public static int lineCount() {
        return PARSED.size();
    }

    /**
     * @param history moves played so far from the standard start position
     * @return a book move, or 0 when the game has left the book
     */
    public static int pick(int[] history, int length, Random rnd) {
        if (length >= 12) return 0;
        List<Integer> candidates = new ArrayList<>();
        for (int[] line : PARSED) {
            if (line.length <= length) continue;
            boolean match = true;
            for (int i = 0; i < length; i++) {
                if (line[i] != history[i]) { match = false; break; }
            }
            if (match) candidates.add(line[length]);
        }
        if (candidates.isEmpty()) return 0;
        return candidates.get(rnd.nextInt(candidates.size()));
    }
}
