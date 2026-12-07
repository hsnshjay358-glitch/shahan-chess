package com.royalchess.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import com.royalchess.theme.Gfx;
import com.royalchess.theme.PathData;

import java.util.IdentityHashMap;

/** {@link Gfx} implementation on top of an Android Canvas. */
final class AndroidGfx implements Gfx {
    private static final IdentityHashMap<PathData, Path> PATHS = new IdentityHashMap<>();

    private Canvas canvas;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    AndroidGfx(Canvas canvas) {
        this.canvas = canvas;
    }

    /** Lets one instance (and its Paint) be reused for every frame. */
    void setCanvas(Canvas canvas) {
        this.canvas = canvas;
    }

    private static Path toPath(PathData d) {
        synchronized (PATHS) {
            Path cached = PATHS.get(d);
            if (cached != null) return cached;
            final Path p = new Path();
            d.emit(new PathData.Sink() {
                @Override public void moveTo(float x, float y) { p.moveTo(x, y); }
                @Override public void lineTo(float x, float y) { p.lineTo(x, y); }
                @Override public void quadTo(float cx, float cy, float x, float y) { p.quadTo(cx, cy, x, y); }
                @Override public void cubicTo(float a, float b, float c, float dd, float x, float y) { p.cubicTo(a, b, c, dd, x, y); }
                @Override public void close() { p.close(); }
            });
            PATHS.put(d, p);
            return p;
        }
    }

    private void fillStyle(int color) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    private void strokeStyle(float width, int color) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
    }

    @Override public void save() { canvas.save(); }
    @Override public void restore() { canvas.restore(); }
    @Override public void translate(float x, float y) { canvas.translate(x, y); }
    @Override public void scale(float sx, float sy) { canvas.scale(sx, sy); }

    @Override public void fillRect(float x, float y, float w, float h, int color) {
        fillStyle(color);
        canvas.drawRect(x, y, x + w, y + h, paint);
    }

    @Override public void fillRectGradientV(float x, float y, float w, float h, int top, int bottom) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, y, 0, y + h, top, bottom, Shader.TileMode.CLAMP));
        canvas.drawRect(x, y, x + w, y + h, paint);
        paint.setShader(null);
    }

    @Override public void strokeRect(float x, float y, float w, float h, float width, int color) {
        strokeStyle(width, color);
        canvas.drawRect(x, y, x + w, y + h, paint);
    }

    @Override public void fillCircle(float cx, float cy, float r, int color) {
        fillStyle(color);
        canvas.drawCircle(cx, cy, r, paint);
    }

    @Override public void strokeCircle(float cx, float cy, float r, float width, int color) {
        strokeStyle(width, color);
        canvas.drawCircle(cx, cy, r, paint);
    }

    @Override public void fillPath(PathData p, int top, int bottom, float y0, float y1) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, y0, 0, y1, top, bottom, Shader.TileMode.CLAMP));
        canvas.drawPath(toPath(p), paint);
        paint.setShader(null);
    }

    @Override public void strokePath(PathData p, float width, int color) {
        strokeStyle(width, color);
        canvas.drawPath(toPath(p), paint);
    }

    @Override public void drawText(String s, float x, float y, float size, int color, int align, boolean bold) {
        fillStyle(color);
        paint.setTypeface(bold ? Ui.bold() : Ui.regular());
        paint.setTextSize(size);
        paint.setTextAlign(align == ALIGN_CENTER ? Paint.Align.CENTER
                : (align == ALIGN_RIGHT ? Paint.Align.RIGHT : Paint.Align.LEFT));
        canvas.drawText(s, x, y, paint);
    }
}
