import com.royalchess.theme.Gfx;
import com.royalchess.theme.PathData;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayDeque;
import java.awt.geom.AffineTransform;

/** Java2D implementation of {@link Gfx}, used only for desktop preview and store images. */
final class Java2DGfx implements Gfx {
    private final Graphics2D g;
    private final Font regular, bold;
    private final ArrayDeque<AffineTransform> stack = new ArrayDeque<>();

    Java2DGfx(Graphics2D g, Font regular, Font bold) {
        this.g = g;
        this.regular = regular;
        this.bold = bold;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    private static Color c(int argb) { return new Color(argb, true); }

    @Override public void save() { stack.push(g.getTransform()); }
    @Override public void restore() { g.setTransform(stack.pop()); }
    @Override public void translate(float x, float y) { g.translate(x, y); }
    @Override public void scale(float sx, float sy) { g.scale(sx, sy); }

    @Override public void fillRect(float x, float y, float w, float h, int color) {
        g.setPaint(c(color));
        g.fill(new Rectangle2D.Float(x, y, w, h));
    }

    @Override public void fillRectGradientV(float x, float y, float w, float h, int top, int bottom) {
        g.setPaint(new GradientPaint(0, y, c(top), 0, y + h, c(bottom)));
        g.fill(new Rectangle2D.Float(x, y, w, h));
    }

    @Override public void strokeRect(float x, float y, float w, float h, float width, int color) {
        g.setPaint(c(color));
        g.setStroke(new BasicStroke(width));
        g.draw(new Rectangle2D.Float(x, y, w, h));
    }

    @Override public void fillCircle(float cx, float cy, float r, int color) {
        g.setPaint(c(color));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
    }

    @Override public void strokeCircle(float cx, float cy, float r, float width, int color) {
        g.setPaint(c(color));
        g.setStroke(new BasicStroke(width));
        g.draw(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
    }

    private static Path2D.Float toPath(PathData p) {
        final Path2D.Float path = new Path2D.Float();
        p.emit(new PathData.Sink() {
            @Override public void moveTo(float x, float y) { path.moveTo(x, y); }
            @Override public void lineTo(float x, float y) { path.lineTo(x, y); }
            @Override public void quadTo(float cx, float cy, float x, float y) { path.quadTo(cx, cy, x, y); }
            @Override public void cubicTo(float a, float b, float c2, float d, float x, float y) { path.curveTo(a, b, c2, d, x, y); }
            @Override public void close() { path.closePath(); }
        });
        return path;
    }

    @Override public void fillPath(PathData p, int top, int bottom, float y0, float y1) {
        g.setPaint(new GradientPaint(0, y0, c(top), 0, y1, c(bottom)));
        g.fill(toPath(p));
    }

    @Override public void strokePath(PathData p, float width, int color) {
        g.setPaint(c(color));
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(toPath(p));
    }

    @Override public void drawText(String s, float x, float y, float size, int color, int align, boolean isBold) {
        Font f = (isBold ? bold : regular).deriveFont(size);
        g.setFont(f);
        g.setPaint(c(color));
        float w = g.getFontMetrics().stringWidth(s);
        float dx = align == ALIGN_CENTER ? -w / 2f : (align == ALIGN_RIGHT ? -w : 0f);
        g.drawString(s, x + dx, y);
    }
}
