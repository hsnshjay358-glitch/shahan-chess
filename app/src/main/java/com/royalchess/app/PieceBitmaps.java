package com.royalchess.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;

import com.royalchess.theme.BoardPainter;
import com.royalchess.theme.Theme;

/** Lazily rendered, cached bitmaps for the twelve pieces at one size (about 70 KB each at 135 px). */
final class PieceBitmaps {
    private final Bitmap[] cache = new Bitmap[13];
    private final Theme theme;
    private final int size;

    PieceBitmaps(Theme theme, int size) {
        this.theme = theme;
        this.size = Math.max(8, size);
    }

    /** @param piece +1..+6 white, -1..-6 black */
    Bitmap get(int piece) {
        int idx = piece + 6;
        Bitmap b = cache[idx];
        if (b == null) {
            b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            BoardPainter.drawPiece(new AndroidGfx(new Canvas(b)), theme, piece, 0, 0, size);
            cache[idx] = b;
        }
        return b;
    }

    void release() {
        for (int i = 0; i < cache.length; i++) {
            if (cache[i] != null) {
                cache[i].recycle();
                cache[i] = null;
            }
        }
    }
}
