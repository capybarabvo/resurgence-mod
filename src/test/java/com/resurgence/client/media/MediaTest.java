package com.resurgence.client.media;

import org.jcodec.api.SequenceEncoder;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Picture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MediaTest {
    @TempDir
    Path dir;

    private static MediaClip decode(Path file) throws IOException {
        MediaClip[] out = new MediaClip[1];
        MediaDecoder.decode(file, false, () -> false, c -> out[0] = c);
        assertTrue(out[0].complete());
        return out[0];
    }

    private static BufferedImage plain(int w, int h, Color color) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, w, h);
        g.dispose();
        return img;
    }

    private static void near(int expected, int actual) {
        for (int shift = 0; shift < 32; shift += 8) {
            assertEquals(expected >> shift & 255, actual >> shift & 255, 12, Integer.toHexString(expected) + " / " + Integer.toHexString(actual));
        }
    }

    @Test
    void png() throws IOException {
        BufferedImage img = plain(2000, 1000, Color.RED);
        for (int y = 0; y < 1000; y++) {
            for (int x = 0; x < 1000; x++) {
                img.setRGB(x, y, 0);
            }
        }
        Path file = dir.resolve("a.png");
        ImageIO.write(img, "png", file.toFile());
        MediaClip c = decode(file);
        assertEquals(1024, c.width);
        assertEquals(512, c.height);
        MediaDecoder.decode(file, true, () -> false, l -> assertEquals(2000, l.width)); // sharp behind the main screen
        assertEquals(0, c.indexAt(123456));
        int[] p = c.pixels(0);
        assertEquals(0, p[10] >>> 24);
        near(0xFFFF0000, p[1000]);
    }

    @Test
    void gifKeepsWhatLaterFramesDoNotCover() throws Exception {
        Path file = dir.resolve("a.gif");
        ImageWriter w = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(file.toFile())) {
            w.setOutput(out);
            w.prepareWriteSequence(null);
            frame(w, plain(40, 40, Color.BLUE), 0, 0, 10, "none");
            frame(w, plain(20, 40, Color.YELLOW), 20, 0, 20, "restoreToBackgroundColor");
            frame(w, plain(10, 10, Color.RED), 0, 0, 30, "none");
            w.endWriteSequence();
        }
        MediaClip c = decode(file);
        assertEquals(3, c.count());
        assertEquals(600, c.duration());
        assertEquals(0, c.indexAt(99));
        assertEquals(1, c.indexAt(100));
        assertEquals(2, c.indexAt(599));
        assertEquals(1, c.indexAt(600 + 150));
        near(0xFF0000FF, c.pixels(1)[5]);
        near(0xFFFFFF00, c.pixels(1)[30]);
        near(0xFFFF0000, c.pixels(2)[5]);
        near(0xFF0000FF, c.pixels(2)[15]);
        assertEquals(0, c.pixels(2)[30] >>> 24);
    }

    private static void frame(ImageWriter w, BufferedImage img, int x, int y, int delay, String disposal) throws IOException {
        IIOMetadata meta = w.getDefaultImageMetadata(new ImageTypeSpecifier(img), null);
        String format = "javax_imageio_gif_image_1.0";
        IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);
        IIOMetadataNode place = (IIOMetadataNode) root.getElementsByTagName("ImageDescriptor").item(0);
        place.setAttribute("imageLeftPosition", "" + x);
        place.setAttribute("imageTopPosition", "" + y);
        IIOMetadataNode control = (IIOMetadataNode) root.getElementsByTagName("GraphicControlExtension").item(0);
        control.setAttribute("delayTime", "" + delay);
        control.setAttribute("disposalMethod", disposal);
        meta.setFromTree(format, root);
        w.writeToSequence(new IIOImage(img, null, meta), null);
    }

    @Test
    void mp4() throws Exception {
        Path file = dir.resolve("a.mp4");
        SequenceEncoder e = SequenceEncoder.createSequenceEncoder(file.toFile(), 10);
        for (int i = 0; i < 20; i++) {
            Picture p = Picture.create(64, 128, ColorSpace.RGB);
            byte[] rgb = p.getPlaneData(0);
            for (int k = 0; k < rgb.length; k++) {
                rgb[k] = (byte) ((k % 3 == (i < 10 ? 0 : 2) ? 200 : 20) - 128);
            }
            e.encodeNativeFrame(p);
        }
        e.finish();
        MediaClip c = decode(file);
        assertEquals(64, c.width);
        assertEquals(128, c.height);
        assertEquals(20, c.count());
        assertEquals(2000, c.duration(), 100);
        int red = c.pixels(c.indexAt(500))[64 * 60 + 30];
        int blue = c.pixels(c.indexAt(1500))[64 * 60 + 30];
        assertTrue((red >> 16 & 255) > 150 && (red & 255) < 70, Integer.toHexString(red));
        assertTrue((blue & 255) > 150 && (blue >> 16 & 255) < 70, Integer.toHexString(blue));
    }

    @Test
    void refusesOtherFiles() throws IOException {
        Path text = Files.writeString(dir.resolve("a.txt"), "just some text, not a picture");
        assertThrows(MediaDecoder.Unsupported.class, () -> decode(text));
        Path webm = Files.write(dir.resolve("a.webm"), new byte[] {0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, 0, 0, 0, 0, 0, 0});
        assertTrue(assertThrows(MediaDecoder.Unsupported.class, () -> decode(webm)).getMessage().contains("MP4"));
        assertThrows(MediaDecoder.Unsupported.class, () -> MediaSource.open("C:\\no\\such.png", dir, () -> false));
        assertThrows(MediaDecoder.Unsupported.class, () -> MediaSource.open("<>|?*", dir, () -> false));
    }

    @Test
    void sources() {
        assertEquals("C:\\my pictures\\a.png", MediaSource.clean("  \"C:\\my pictures\\a.png\"\r\nmore"));
        assertEquals("", MediaSource.clean(null));
        assertEquals("a.gif", MediaSource.name("https://example.com/x/a.gif?size=2"));
        assertEquals("a.png", MediaSource.name("C:\\my pictures\\a.png"));
        assertTrue(MediaSource.isLink("HTTPS://example.com"));
        String head = "<meta property=\"og:image\" content=\"https://e.com/a.gif?x=1&amp;y=2\">";
        assertEquals("https://e.com/a.gif?x=1&y=2", MediaSource.mediaIn(head));
        assertEquals("https://e.com/a.mp4", MediaSource.mediaIn(head + "<meta content='https://e.com/a.mp4' property=\"og:video\">"));
        assertNull(MediaSource.mediaIn("<html><meta charset=utf-8></html>"));
    }

    @Test
    void quarterTurn() {
        int[] p = {1, 2, 3, 4, 5, 6}; // 3 x 2
        assertEquals("[4, 1, 5, 2, 6, 3]", java.util.Arrays.toString(MediaDecoder.turn(p, 3, 2, 1)));
        assertEquals("[6, 5, 4, 3, 2, 1]", java.util.Arrays.toString(MediaDecoder.turn(p, 3, 2, 2)));
        assertEquals("[3, 6, 2, 5, 1, 4]", java.util.Arrays.toString(MediaDecoder.turn(p, 3, 2, 3)));
    }
}
