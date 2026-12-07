import com.royalchess.engine.Chess;
import com.royalchess.engine.Position;
import com.royalchess.theme.BoardPainter;
import com.royalchess.theme.Gfx;
import com.royalchess.theme.Theme;
import com.royalchess.theme.Themes;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Renders the store promo images with the game's own board/piece drawing code.
 * Usage: StoreArt <font-dir> <out-dir>. These are promo renders, NOT screenshots of a running device.
 */
public final class StoreArt {
    static Theme T = Themes.ROYAL;
    static Font regular, bold;

    public static void main(String[] a) throws Exception {
        regular = Font.createFont(Font.TRUETYPE_FONT, new File(a[0], "DejaVuSans.ttf"));
        bold = Font.createFont(Font.TRUETYPE_FONT, new File(a[0], "DejaVuSans-Bold.ttf"));
        File out = new File(a[1]);
        out.mkdirs();

        String italian = "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R w KQkq - 0 6";
        String middle = "r2q1rk1/pp2bppp/2n1pn2/2pp4/3P1B2/2PBPN2/PP1N1PPP/R2Q1RK1 w - - 0 9";
        String endgame = "6k1/5ppp/8/8/8/2Q5/5PPP/6K1 w - - 0 1";
        String check = "r1bqkb1r/pppp1Qpp/2n2n2/4p3/2B1P3/8/PPPP1PPP/RNB1K1NR b KQkq - 0 4";

        feature(new File(out, "feature-1024x500.png"), italian);
        shot(new File(out, "screenshot-1.png"), "شطرنج کامل با قوانین رسمی",
                "قلعه، آن‌پاسان، ترفیع سرباز، کیش و مات", italian, "d2", "d3", "f3", null);
        shot(new File(out, "screenshot-2.png"), "سه سطح هوش مصنوعی",
                "آسان  •  متوسط  •  سخت", middle, "e2", "e3", "f3", null);
        shot(new File(out, "screenshot-3.png"), "کاملاً آفلاین",
                "بدون اینترنت، بدون ثبت‌نام، بدون مجوز", endgame, null, null, "c3", null);
        shot(new File(out, "screenshot-4.png"), "ذخیره، برگشت و زمان‌سنج",
                "بازی را هر زمان ادامه دهید", check, "h5", "f7", null, "e8");
    }

    static Graphics2D hq(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    static void background(Graphics2D g2, Gfx g, int w, int h) {
        g.fillRectGradientV(0, 0, w, h, T.bgTop, T.bgBottom);
        float r = Math.max(w, h) * 0.6f;
        g2.setPaint(new RadialGradientPaint(w * 0.5f, h * 0.35f, r, new float[]{0f, 1f},
                new Color[]{new Color(0x33E8C45C, true), new Color(0x00E8C45C, true)}));
        g2.fillRect(0, 0, w, h);
    }

    /** Largest size (<= start) at which the text fits in maxW. */
    static float fit(Graphics2D g2, String text, float maxW, float start, boolean isBold) {
        float size = start;
        while (size > 12 && g2.getFontMetrics((isBold ? bold : regular).deriveFont(size)).stringWidth(text) > maxW) size -= 2;
        return size;
    }

    static int sq(String s) { return (s.charAt(1) - '1') * 8 + (s.charAt(0) - 'a'); }

    static void board(Gfx g, float x, float y, float size, String fen, String lastFrom, String lastTo, String selected, String checkSq) {
        Position p = Position.fromFen(fen);
        g.save();
        g.fillRect(x + size * 0.01f, y + size * 0.018f, size, size, 0x66000000);
        g.translate(x, y);
        BoardPainter.drawBase(g, T, size, false, true);
        float cell = BoardPainter.cell(size);
        String[] last = {lastFrom, lastTo};
        for (String q : last) {
            if (q != null) g.fillRect(BoardPainter.squareX(size, sq(q) & 7, false), BoardPainter.squareY(size, sq(q) >> 3, false), cell, cell, T.lastMove);
        }
        if (checkSq != null) {
            g.fillRect(BoardPainter.squareX(size, sq(checkSq) & 7, false), BoardPainter.squareY(size, sq(checkSq) >> 3, false), cell, cell, T.check);
        }
        if (selected != null) {
            int f = sq(selected);
            g.fillRect(BoardPainter.squareX(size, f & 7, false), BoardPainter.squareY(size, f >> 3, false), cell, cell, T.selected);
            for (int m : p.legalMoves()) {
                if (Chess.from(m) == f) {
                    int t = Chess.to(m);
                    boolean cap = p.b[t] != 0;
                    boolean light = BoardPainter.isLight(t & 7, t >> 3);
                    BoardPainter.drawHint(g, T, cap ? BoardPainter.HINT_CAPTURE : BoardPainter.HINT_MOVE, light,
                            BoardPainter.squareX(size, t & 7, false), BoardPainter.squareY(size, t >> 3, false), cell);
                }
            }
        }
        for (int s = 0; s < 64; s++) {
            if (p.b[s] != 0) {
                BoardPainter.drawPiece(g, T, p.b[s], BoardPainter.squareX(size, s & 7, false), BoardPainter.squareY(size, s >> 3, false), cell);
            }
        }
        g.restore();
    }

    static void feature(File f, String fen) throws Exception {
        int w = 1024, h = 500;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = hq(img);
        Gfx g = new Java2DGfx(g2, regular, bold);
        background(g2, g, w, h);
        board(g, 40, 40, 420, fen, "d2", "d3", "f3", null);
        float cx = 740;
        g.drawText("شطرنج شاهان", cx, 235, fit(g2, "شطرنج شاهان", 440, 82, true), T.gold, Gfx.ALIGN_CENTER, true);
        g.fillRect(cx - 190, 262, 380, 4, T.goldDark);
        g.drawText("بازی شطرنج کامل و آفلاین", cx, 322, 31, T.text, Gfx.ALIGN_CENTER, false);
        String feat = "سه سطح هوش مصنوعی  •  زمان‌سنج  •  ذخیره و ادامه";
        g.drawText(feat, cx, 380, fit(g2, feat, 480, 22, false), T.textDim, Gfx.ALIGN_CENTER, false);
        g2.dispose();
        ImageIO.write(img, "png", f);
    }

    static void shot(File f, String title, String sub, String fen, String lf, String lt, String sel, String chk) throws Exception {
        int w = 1080, h = 1920;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = hq(img);
        Gfx g = new Java2DGfx(g2, regular, bold);
        background(g2, g, w, h);
        g.drawText(title, w / 2f, 260, fit(g2, title, 960, 76, true), T.gold, Gfx.ALIGN_CENTER, true);
        g.fillRect(w / 2f - 150, 300, 300, 5, T.goldDark);
        g.drawText(sub, w / 2f, 380, fit(g2, sub, 960, 40, false), T.text, Gfx.ALIGN_CENTER, false);
        board(g, 50, 520, 980, fen, lf, lt, sel, chk);
        g.drawText("شطرنج شاهان", w / 2f, 1700, 56, T.gold, Gfx.ALIGN_CENTER, true);
        g.drawText("آفلاین  •  راست‌چین  •  فارسی", w / 2f, 1770, 34, T.textDim, Gfx.ALIGN_CENTER, false);
        g2.dispose();
        ImageIO.write(img, "png", f);
    }
}
