import com.royalchess.theme.BoardPainter;
import com.royalchess.theme.Themes;
import com.royalchess.theme.Theme;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Renders every piece (both colours, both square colours) so the artwork can be inspected. */
public final class PieceSheet {
    public static void main(String[] args) throws Exception {
        Theme t = Themes.ROYAL;
        int cell = 200;
        BufferedImage img = new BufferedImage(cell * 6, cell * 4, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        Font f = new Font("DejaVu Sans", Font.PLAIN, 12);
        Java2DGfx g = new Java2DGfx(g2, f, f.deriveFont(Font.BOLD));
        for (int row = 0; row < 4; row++) {
            boolean white = row < 2;
            boolean lightSq = row % 2 == 0;
            for (int i = 0; i < 6; i++) {
                int type = i + 1;
                g.fillRectGradientV(i * cell, row * cell, cell, cell,
                        lightSq ? t.lightTop : t.darkTop, lightSq ? t.lightBottom : t.darkBottom);
                BoardPainter.drawPiece(g, t, white ? type : -type, i * cell, row * cell, cell);
            }
        }
        g2.dispose();
        ImageIO.write(img, "png", new File(args[0]));
    }
}
