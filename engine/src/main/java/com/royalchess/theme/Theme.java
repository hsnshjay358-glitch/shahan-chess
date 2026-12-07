package com.royalchess.theme;

/**
 * A complete visual theme. New themes are added by creating another instance and
 * registering it in {@link Themes}; nothing else in the app needs to change.
 */
public final class Theme {

    /** Colours for one side's pieces. */
    public static final class PieceStyle {
        public final int fillTop, fillBottom, outline, halo, detail;
        public PieceStyle(int fillTop, int fillBottom, int outline, int halo, int detail) {
            this.fillTop = fillTop;
            this.fillBottom = fillBottom;
            this.outline = outline;
            this.halo = halo;
            this.detail = detail;
        }
    }

    public final String id;
    public final String nameFa;

    // app chrome
    public final int bgTop, bgBottom, panel, panelBorder, gold, goldDark, text, textDim, danger, success;
    // board
    public final int frameTop, frameBottom, frameInner, coord;
    public final int lightTop, lightBottom, darkTop, darkBottom;
    public final int selected, lastMove, check, hintLight, hintDark;

    public final PieceStyle white, black;
    /** Piece artwork: index 1..6 (pawn..king), each a set of fill shapes and detail lines. */
    public final PieceArt art;

    public Theme(String id, String nameFa,
                 int bgTop, int bgBottom, int panel, int panelBorder, int gold, int goldDark,
                 int text, int textDim, int danger, int success,
                 int frameTop, int frameBottom, int frameInner, int coord,
                 int lightTop, int lightBottom, int darkTop, int darkBottom,
                 int selected, int lastMove, int check, int hintLight, int hintDark,
                 PieceStyle white, PieceStyle black, PieceArt art) {
        this.id = id;
        this.nameFa = nameFa;
        this.bgTop = bgTop;
        this.bgBottom = bgBottom;
        this.panel = panel;
        this.panelBorder = panelBorder;
        this.gold = gold;
        this.goldDark = goldDark;
        this.text = text;
        this.textDim = textDim;
        this.danger = danger;
        this.success = success;
        this.frameTop = frameTop;
        this.frameBottom = frameBottom;
        this.frameInner = frameInner;
        this.coord = coord;
        this.lightTop = lightTop;
        this.lightBottom = lightBottom;
        this.darkTop = darkTop;
        this.darkBottom = darkBottom;
        this.selected = selected;
        this.lastMove = lastMove;
        this.check = check;
        this.hintLight = hintLight;
        this.hintDark = hintDark;
        this.white = white;
        this.black = black;
        this.art = art;
    }
}
