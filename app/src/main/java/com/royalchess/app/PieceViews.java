package com.royalchess.app;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import com.royalchess.theme.BoardPainter;
import com.royalchess.theme.Theme;

/** Small views that draw themed pieces outside the board. */
final class PieceViews {
    private PieceViews() {}

    /** Row of captured pieces, most valuable first, slightly overlapping. */
    static final class Captured extends View {
        private static final int[] ORDER = {5, 4, 3, 2, 1}; // queen, rook, bishop, knight, pawn
        private final Theme theme;
        private final AndroidGfx gfx = new AndroidGfx(null);
        private final int[] counts = new int[7];
        private int sign = 1;
        private final int heightPx;

        Captured(Context c, Theme theme) {
            super(c);
            this.theme = theme;
            heightPx = Ui.dp(c, 22);
        }

        /** @param captured counts per piece type (index 1..6); @param ownerColor colour those pieces belonged to */
        void set(int[] captured, int ownerColor) {
            System.arraycopy(captured, 0, counts, 0, 7);
            sign = ownerColor == 0 ? 1 : -1;
            requestLayout();
            invalidate();
        }

        private int total() {
            int n = 0;
            for (int t : ORDER) n += counts[t];
            return n;
        }

        private float step() { return heightPx * 0.62f; }

        @Override protected void onMeasure(int w, int h) {
            int n = total();
            int width = n == 0 ? 0 : Math.round(step() * (n - 1) + heightPx);
            setMeasuredDimension(width, heightPx);
        }

        @Override protected void onDraw(Canvas canvas) {
            gfx.setCanvas(canvas);
            float x = 0;
            for (int t : ORDER) {
                for (int i = 0; i < counts[t]; i++) {
                    BoardPainter.drawPiece(gfx, theme, sign * t, x, 0, heightPx);
                    x += step();
                }
            }
        }
    }

    /** One piece on a dark rounded tile (promotion chooser). */
    static final class Icon extends View {
        private final Theme theme;
        private final int piece;
        private final AndroidGfx gfx = new AndroidGfx(null);

        Icon(Context c, Theme theme, int piece) {
            super(c);
            this.theme = theme;
            this.piece = piece;
            setBackground(Ui.rounded(theme.panel, Ui.dp(c, 12), theme.panelBorder, Math.max(1, Ui.dp(c, 1.5f))));
        }

        @Override protected void onDraw(Canvas canvas) {
            gfx.setCanvas(canvas);
            float s = Math.min(getWidth(), getHeight()) * 0.9f;
            BoardPainter.drawPiece(gfx, theme, piece, (getWidth() - s) / 2f, (getHeight() - s) / 2f, s);
        }
    }
}
