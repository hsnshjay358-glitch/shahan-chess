package com.royalchess.theme;

/**
 * Minimal drawing surface used by {@link BoardPainter}. Implemented once for Android
 * (Canvas/Paint) and once for Java2D (preview + store images).
 * Colours are 0xAARRGGBB. All coordinates are in the current transformed space.
 */
public interface Gfx {
    int ALIGN_LEFT = 0, ALIGN_CENTER = 1, ALIGN_RIGHT = 2;

    void save();
    void restore();
    void translate(float x, float y);
    void scale(float sx, float sy);

    void fillRect(float x, float y, float w, float h, int color);
    void fillRectGradientV(float x, float y, float w, float h, int top, int bottom);
    void strokeRect(float x, float y, float w, float h, float width, int color);
    void fillCircle(float cx, float cy, float r, int color);
    void strokeCircle(float cx, float cy, float r, float width, int color);

    /** Fills a path with a vertical gradient spanning y0..y1 (in current space). */
    void fillPath(PathData p, int top, int bottom, float y0, float y1);
    void strokePath(PathData p, float width, int color);

    /** Draws text with its baseline at y. */
    void drawText(String s, float x, float y, float size, int color, int align, boolean bold);
}
