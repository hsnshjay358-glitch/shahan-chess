package com.royalchess.theme;

/**
 * Vector artwork for the six piece types in a 100 x 100 design space.
 * "fills" are closed silhouettes (gradient fill + outline); "details" are accent strokes.
 */
public final class PieceArt {

    private final PathData[][] fills = new PathData[7][];
    private final PathData[][] details = new PathData[7][];

    public PieceArt(String[][] fillSpecs, String[][] detailSpecs) {
        for (int t = 1; t <= 6; t++) {
            fills[t] = parseAll(fillSpecs[t]);
            details[t] = parseAll(detailSpecs[t]);
        }
    }

    private static PathData[] parseAll(String[] specs) {
        PathData[] out = new PathData[specs.length];
        for (int i = 0; i < specs.length; i++) out[i] = PathData.parse(specs[i]);
        return out;
    }

    /** @param type 1 pawn .. 6 king */
    public PathData[] fills(int type) { return fills[type]; }
    public PathData[] details(int type) { return details[type]; }

    // Shared pedestal used by every piece.
    private static final String BASE = "R 21 84 58 9 4.5";
    private static final String FOOT = "R 27 78 46 7 3";

    public static final PieceArt CLASSIC;

    static {
        String[][] f = new String[7][];
        String[][] d = new String[7][];

        // ---- pawn -------------------------------------------------------
        f[1] = new String[]{
                BASE,
                "M33 78 C35 66 40 58 44 52 L56 52 C60 58 65 66 67 78 Z",
                "R 36 46 28 8 4",
                "O 50 30 12.5 12.5"
        };
        d[1] = new String[]{"M40 62 C45 66 55 66 60 62"};

        // ---- rook -------------------------------------------------------
        f[2 + 2] = new String[]{ // index 4
                BASE,
                FOOT,
                "M33 78 L36 44 L64 44 L67 78 Z",
                "M30 44 L30 20 L40 20 L40 27 L45 27 L45 20 L55 20 L55 27 L60 27 L60 20 L70 20 L70 44 Z"
        };
        d[4] = new String[]{"M30 33 L70 33", "M37 56 L63 56", "M36 66 L64 66"};

        // ---- knight -----------------------------------------------------
        f[2] = new String[]{
                BASE,
                FOOT,
                "M31 78 C30 66 33 56 40 48 C45 42 49 39 48 35 C44 36 40 38 37 42 L33 40 "
                        + "C30 38 28 36 28 33 C30 27 35 21 41 17 L44 8 L52 14 C54 13 56 13 58 13 "
                        + "C71 16 79 30 77 49 C76 60 74 70 75 78 Z"
        };
        d[2] = new String[]{
                "O 52 28 2.6 2.6",
                "M33 33 L38 35",
                "M58 20 C66 24 70 34 69 46",
                "M62 30 C67 36 68 46 66 56"
        };

        // ---- bishop -----------------------------------------------------
        f[3] = new String[]{
                BASE,
                FOOT,
                "M36 78 C37 68 42 60 45 52 L55 52 C58 60 63 68 64 78 Z",
                "R 36 47 28 7 3.5",
                "M50 16 C62 24 66 34 61 43 C59 46 56 47 50 47 C44 47 41 46 39 43 C34 34 38 24 50 16 Z",
                "O 50 12 4.2 4.2"
        };
        d[3] = new String[]{"M47 28 L53 34", "M44 63 C48 66 52 66 56 63"};

        // ---- queen ------------------------------------------------------
        f[5] = new String[]{
                BASE,
                FOOT,
                "M33 78 C34 68 38 60 40 50 L60 50 C62 60 66 68 67 78 Z",
                "R 33 45 34 7 3.5",
                "M33 45 L26 22 L38 34 L43 16 L50 32 L57 16 L62 34 L74 22 L67 45 Z",
                "O 26 19 4 4", "O 43 13 4 4", "O 57 13 4 4", "O 74 19 4 4", "O 50 28 3.4 3.4"
        };
        d[5] = new String[]{"M38 62 C45 66 55 66 62 62"};

        // ---- king -------------------------------------------------------
        f[6] = new String[]{
                BASE,
                FOOT,
                "M33 78 C34 68 38 60 40 50 L60 50 C62 60 66 68 67 78 Z",
                "R 33 45 34 7 3.5",
                "M35 45 C32 33 38 26 50 26 C62 26 68 33 65 45 Z",
                "M46 6 L54 6 L54 12 L60 12 L60 19 L54 19 L54 26 L46 26 L46 19 L40 19 L40 12 L46 12 Z"
        };
        d[6] = new String[]{"M38 62 C45 66 55 66 62 62", "M50 32 L50 42"};

        CLASSIC = new PieceArt(f, d);
    }
}
