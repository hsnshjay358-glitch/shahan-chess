package com.royalchess.theme;

import java.util.ArrayList;
import java.util.List;

/**
 * Platform independent vector path parsed from a tiny command language so the very
 * same piece artwork is drawn by Android Canvas and by the desktop preview renderer.
 *
 * Commands (coordinates in a 100 x 100 design space, y grows downwards):
 *   M x y | L x y | Q cx cy x y | C c1x c1y c2x c2y x y | Z
 *   O cx cy rx ry        closed ellipse
 *   R x y w h r          closed rounded rectangle
 */
public final class PathData {

    /** Receiver implemented by the Android and Java2D adapters. */
    public interface Sink {
        void moveTo(float x, float y);
        void lineTo(float x, float y);
        void quadTo(float cx, float cy, float x, float y);
        void cubicTo(float c1x, float c1y, float c2x, float c2y, float x, float y);
        void close();
    }

    private static final float K = 0.5522847498f; // circle approximation with cubic curves

    private final float[] data;   // flattened: opcode followed by its operands
    private final String source;

    private PathData(float[] data, String source) {
        this.data = data;
        this.source = source;
    }

    public String source() { return source; }

    public static PathData parse(String spec) {
        // operators may be written glued to their first number ("M33 78"); split them out
        String[] t = spec.replaceAll("([MLQCZOR])", " $1 ").trim().split("\\s+");
        List<Float> out = new ArrayList<>();
        int i = 0;
        while (i < t.length) {
            String op = t[i++];
            switch (op) {
                case "M": case "L": add(out, op, t, i, 2); i += 2; break;
                case "Q": case "O": add(out, op, t, i, 4); i += 4; break;
                case "C": add(out, op, t, i, 6); i += 6; break;
                case "R": add(out, op, t, i, 5); i += 5; break;
                case "Z": out.add((float) 'Z'); break;
                default: throw new IllegalArgumentException("bad path op '" + op + "' in: " + spec);
            }
        }
        float[] d = new float[out.size()];
        for (int k = 0; k < d.length; k++) d[k] = out.get(k);
        return new PathData(d, spec);
    }

    private static void add(List<Float> out, String op, String[] t, int from, int n) {
        if (from + n > t.length) throw new IllegalArgumentException("path op " + op + " is missing operands");
        out.add((float) op.charAt(0));
        for (int k = 0; k < n; k++) out.add(Float.parseFloat(t[from + k]));
    }

    public void emit(Sink s) {
        int i = 0;
        while (i < data.length) {
            char op = (char) data[i++];
            switch (op) {
                case 'M': s.moveTo(data[i], data[i + 1]); i += 2; break;
                case 'L': s.lineTo(data[i], data[i + 1]); i += 2; break;
                case 'Q': s.quadTo(data[i], data[i + 1], data[i + 2], data[i + 3]); i += 4; break;
                case 'C':
                    s.cubicTo(data[i], data[i + 1], data[i + 2], data[i + 3], data[i + 4], data[i + 5]);
                    i += 6;
                    break;
                case 'Z': s.close(); break;
                case 'O': {
                    float cx = data[i], cy = data[i + 1], rx = data[i + 2], ry = data[i + 3];
                    i += 4;
                    s.moveTo(cx + rx, cy);
                    s.cubicTo(cx + rx, cy + K * ry, cx + K * rx, cy + ry, cx, cy + ry);
                    s.cubicTo(cx - K * rx, cy + ry, cx - rx, cy + K * ry, cx - rx, cy);
                    s.cubicTo(cx - rx, cy - K * ry, cx - K * rx, cy - ry, cx, cy - ry);
                    s.cubicTo(cx + K * rx, cy - ry, cx + rx, cy - K * ry, cx + rx, cy);
                    s.close();
                    break;
                }
                case 'R': {
                    float x = data[i], y = data[i + 1], w = data[i + 2], h = data[i + 3], r = data[i + 4];
                    i += 5;
                    r = Math.min(r, Math.min(w, h) / 2f);
                    float k = r * (1f - K);
                    s.moveTo(x + r, y);
                    s.lineTo(x + w - r, y);
                    s.cubicTo(x + w - k, y, x + w, y + k, x + w, y + r);
                    s.lineTo(x + w, y + h - r);
                    s.cubicTo(x + w, y + h - k, x + w - k, y + h, x + w - r, y + h);
                    s.lineTo(x + r, y + h);
                    s.cubicTo(x + k, y + h, x, y + h - k, x, y + h - r);
                    s.lineTo(x, y + r);
                    s.cubicTo(x, y + k, x + k, y, x + r, y);
                    s.close();
                    break;
                }
                default: throw new IllegalStateException("corrupt path data");
            }
        }
    }
}
