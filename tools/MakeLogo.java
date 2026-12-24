import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;

/**
 * Draws the logo of the main screen: java tools/MakeLogo.java src/main/resources/assets/resurgence-client/font/inter_bold.ttf (from the project folder).
 * The font of the menu, with a soft shadow so it can be read on any background. The game's own text would be blurred
 * at this size, so it is a picture: 1024 x 160 for 256 x 40 GUI pixels.
 * White, because the game colors the second half: the number it prints is Logo.HALF in TitleMenu.
 */
public class MakeLogo {
    static final String OUT = "src/client/resources/assets/resurgence-client/textures/gui/title/resurgence.png";
    static final int W = 1024, H = 160, WIDE = 976, TOP = 22;

    public static void main(String[] args) throws Exception {
        Font font = Font.createFont(Font.TRUETYPE_FONT, new File(args[0])).deriveFont(200f)
                .deriveFont(Map.of(TextAttribute.TRACKING, 0.12, TextAttribute.KERNING, TextAttribute.KERNING_ON));
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = smooth(img);
        Shape text = new java.awt.font.TextLayout("RESURGENCE", font, g.getFontRenderContext()).getOutline(null);
        Rectangle2D b = text.getBounds2D();
        double scale = WIDE / b.getWidth();
        AffineTransform at = AffineTransform.getTranslateInstance((W - WIDE) / 2.0, TOP);
        at.scale(scale, scale);
        at.translate(-b.getX(), -b.getY());
        text = at.createTransformedShape(text);
        double first = new java.awt.font.TextLayout("RESUR", font, g.getFontRenderContext()).getAdvance() - 0.06 * font.getSize2D();
        System.out.println(Math.round((at.getTranslateX() + first * scale) / 4));

        BufferedImage shadow = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D s = smooth(shadow);
        s.translate(0, 7);
        s.setColor(new Color(0, 0, 0, 175));
        s.fill(text);
        s.dispose();
        g.drawImage(blur(shadow, 9), 0, 0, null);
        b = text.getBounds2D();
        g.setPaint(new GradientPaint(0, (float) b.getY(), Color.WHITE, 0, (float) b.getMaxY(), new Color(0xDDE3EC)));
        g.fill(text);
        g.dispose();
        ImageIO.write(img, "png", new File(OUT));
        Files.writeString(Path.of(OUT + ".mcmeta"), "{\"texture\": {\"blur\": true, \"clamp\": true}}\n");
    }

    static Graphics2D smooth(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    static BufferedImage blur(BufferedImage img, int r) {
        float[] k = new float[2 * r + 1];
        Arrays.fill(k, 1f / k.length);
        for (int i = 0; i < 3; i++) {
            img = new ConvolveOp(new Kernel(k.length, 1, k), ConvolveOp.EDGE_ZERO_FILL, null).filter(img, null);
            img = new ConvolveOp(new Kernel(1, k.length, k), ConvolveOp.EDGE_ZERO_FILL, null).filter(img, null);
        }
        return img;
    }
}
