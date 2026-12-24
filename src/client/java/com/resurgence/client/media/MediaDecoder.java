package com.resurgence.client.media;

/* Videos are decoded by JCodec (https://github.com/jcodec/jcodec), FreeBSD License. See THIRD_PARTY_NOTICES.txt. */

import org.jcodec.api.FrameGrab;
import org.jcodec.api.PictureWithMetadata;
import org.jcodec.common.Codec;
import org.jcodec.common.DemuxerTrackMeta;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Picture;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Iterator;
import java.util.PriorityQueue;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Turns a PNG, JPG, BMP, GIF or video file into a {@link MediaClip}. Slow: never on the render thread. */
public final class MediaDecoder {
    private MediaDecoder() {}

    /** A problem that is shown to the player as it is. */
    public static final class Unsupported extends IOException {
        public Unsupported(String message) {
            super(message);
        }
    }

    /** The largest picture, and the largest frame of something that moves. */
    private record Limits(int still, int movingW, int movingH) {}

    private static final Limits SMALL = new Limits(1024, 512, 320);
    private static final Limits LARGE = new Limits(2560, 1280, 720);
    private static final long MAX_SOURCE_PIXELS = 80_000_000L;
    /** Frames closer together than this are skipped: about 30 per second. */
    private static final long MIN_FRAME_MS = 32;
    /** How many frames H.264 may store out of order. */
    private static final int REORDER = 16;

    /** Decodes the file. The clip is handed over with its first frame and grows from then on. */
    public static void decode(Path file, boolean large, BooleanSupplier cancelled, Consumer<MediaClip> ready) throws IOException {
        Limits max = large ? LARGE : SMALL;
        byte[] head = new byte[16];
        try (InputStream in = Files.newInputStream(file)) {
            in.readNBytes(head, 0, head.length);
        }
        String text = new String(head, StandardCharsets.ISO_8859_1);
        if (text.startsWith("GIF8")) {
            gif(file, max, cancelled, ready);
        } else if (text.startsWith("RIFF") && text.startsWith("WEBP", 8)) {
            throw new Unsupported("WebP is not supported: use PNG, JPG, GIF or MP4");
        } else if (text.startsWith("\u001A\u0045\u00DF\u00A3")) {
            throw new Unsupported("WebM and MKV are not supported: use MP4 with H.264");
        } else if (text.startsWith("ftyp", 4) || text.startsWith("moov", 4) || text.startsWith("mdat", 4)
                || text.startsWith("wide", 4) || text.startsWith("free", 4)) {
            video(file, max, cancelled, ready);
        } else {
            still(file, max, ready);
        }
    }

    // ------------------------------------------------------------------ pictures

    private static void still(Path file, Limits max, Consumer<MediaClip> ready) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new Unsupported("Not a picture or video: use PNG, JPG, GIF or MP4");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                checkSize(reader.getWidth(0), reader.getHeight(0));
                Sink sink = new Sink(ready, max.still, max.still);
                sink.add(argb(reader.read(0)), 0, 1);
                sink.finish();
            } finally {
                reader.dispose();
            }
        }
    }

    private static void gif(Path file, Limits max, BooleanSupplier cancelled, Consumer<MediaClip> ready) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            reader.setInput(in);
            Node screen = child(reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
            int w = screen == null ? reader.getWidth(0) : number(screen, "logicalScreenWidth");
            int h = screen == null ? reader.getHeight(0) : number(screen, "logicalScreenHeight");
            checkSize(w, h);
            BufferedImage canvas = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Sink sink = new Sink(ready, max.movingW, max.movingH);
            long time = 0;
            for (int i = 0; !cancelled.getAsBoolean(); i++) {
                BufferedImage part;
                Node meta;
                try {
                    part = reader.read(i);
                    meta = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                } catch (IndexOutOfBoundsException end) {
                    break;
                } catch (IOException damaged) {
                    if (i == 0) {
                        throw damaged;
                    }
                    break; // what came before the damage is still good
                }
                Node place = child(meta, "ImageDescriptor");
                Node control = child(meta, "GraphicControlExtension");
                Rectangle r = new Rectangle(number(place, "imageLeftPosition"), number(place, "imageTopPosition"),
                        part.getWidth(), part.getHeight());
                String disposal = control == null ? "none" : text(control, "disposalMethod");
                int delay = control == null ? 0 : number(control, "delayTime") * 10;
                if (delay < 20) {
                    delay = 100; // like every browser
                }
                BufferedImage before = "restoreToPrevious".equals(disposal) ? copy(canvas) : null;
                Graphics2D g = canvas.createGraphics();
                g.drawImage(part, r.x, r.y, null);
                g.dispose();
                if (!sink.add(canvas, time, delay)) {
                    break;
                }
                time += delay;
                if (before != null) {
                    canvas = before;
                } else if ("restoreToBackgroundColor".equals(disposal)) {
                    Graphics2D c = canvas.createGraphics();
                    c.setComposite(AlphaComposite.Clear);
                    c.fillRect(r.x, r.y, r.width, r.height);
                    c.dispose();
                }
            }
            sink.finish();
        } finally {
            reader.dispose();
        }
    }

    private static Node child(Node parent, String name) {
        for (Node n = parent == null ? null : parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n.getNodeName().equals(name)) {
                return n;
            }
        }
        return null;
    }

    private static String text(Node n, String attribute) {
        Node a = n == null ? null : n.getAttributes().getNamedItem(attribute);
        return a == null ? "" : a.getNodeValue();
    }

    private static int number(Node n, String attribute) {
        String s = text(n, attribute);
        return s.isEmpty() ? 0 : Integer.parseInt(s);
    }

    private static BufferedImage argb(BufferedImage src) {
        return src.getType() == BufferedImage.TYPE_INT_ARGB ? src : copy(src);
    }

    private static BufferedImage copy(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private static void checkSize(int w, int h) throws Unsupported {
        if (w <= 0 || h <= 0 || (long) w * h > MAX_SOURCE_PIXELS) {
            throw new Unsupported("The picture is too large: " + w + " x " + h);
        }
    }

    // ------------------------------------------------------------------ videos

    private record Waiting(int[] argb, double start, double length) {}

    private interface VideoSource {
        /** The next picture in the order of the file, or null at the end. */
        PictureWithMetadata next() throws Exception;
    }

    private static void video(Path file, Limits max, BooleanSupplier cancelled, Consumer<MediaClip> ready) throws IOException {
        try (SeekableByteChannel in = NIOUtils.readableChannel(file.toFile())) {
            play(mp4(in), max, cancelled, ready);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) { // JCodec throws whatever it runs into when it does not know a format
            throw new IOException(e);
        }
    }

    private static Unsupported codec(Object name) {
        return new Unsupported("This kind of video" + (name == null ? "" : " (" + name + ")") + " is not supported: use MP4 with H.264");
    }

    private static VideoSource mp4(SeekableByteChannel in) throws IOException {
        FrameGrab grab;
        try {
            grab = FrameGrab.createFrameGrab(in);
        } catch (Exception e) {
            throw codec(null);
        }
        Codec codec = grab.getVideoTrack().getMeta() == null ? null : grab.getVideoTrack().getMeta().getCodec();
        if (codec != null && codec != Codec.H264) {
            throw codec(codec);
        }
        return grab::getNativeFrameWithMetadata;
    }

    private static void play(VideoSource source, Limits max, BooleanSupplier cancelled, Consumer<MediaClip> ready) throws Exception {
        PriorityQueue<Waiting> queue = new PriorityQueue<>(Comparator.comparingDouble(Waiting::start));
        Sink sink = new Sink(ready, max.movingW, max.movingH);
        double first = Double.NaN;
        boolean more = true;
        while (more && !cancelled.getAsBoolean()) {
            PictureWithMetadata p;
            try {
                p = source.next();
            } catch (Exception e) {
                if (sink.empty() && queue.isEmpty()) {
                    throw e;
                }
                p = null; // the file is cut off: keep what there is
            }
            if (p != null && p.getPicture() != null) {
                queue.add(new Waiting(sink.convert(p.getPicture(), p.getOrientation()), p.getTimestamp(), p.getDuration()));
            }
            while (!queue.isEmpty() && (p == null || queue.size() > REORDER)) {
                Waiting w = queue.poll();
                if (Double.isNaN(first)) {
                    first = w.start;
                }
                if (!sink.add(w.argb, Math.round((w.start - first) * 1000), Math.round(w.length * 1000))) {
                    more = false;
                    break;
                }
            }
            more &= p != null;
        }
        if (sink.empty() && !cancelled.getAsBoolean()) {
            throw codec(null);
        }
        sink.finish();
    }

    // ------------------------------------------------------------------ scaling

    /** Brings every frame to the size of the clip and leaves out those that come too fast. */
    private static final class Sink {
        private final Consumer<MediaClip> ready;
        private final int maxW;
        private final int maxH;
        private MediaClip clip;
        private int w;
        private int h;
        private long last;

        Sink(Consumer<MediaClip> ready, int maxW, int maxH) {
            this.ready = ready;
            this.maxW = maxW;
            this.maxH = maxH;
        }

        boolean empty() {
            return clip == null;
        }

        void finish() {
            if (clip != null) {
                clip.finish();
            }
        }

        private void size(int srcW, int srcH) {
            if (w == 0) {
                double s = Math.min(1.0, Math.min((double) maxW / srcW, (double) maxH / srcH));
                w = Math.max(1, (int) Math.round(srcW * s));
                h = Math.max(1, (int) Math.round(srcH * s));
            }
        }

        boolean add(BufferedImage img, long start, long length) {
            size(img.getWidth(), img.getHeight());
            int[] src = img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
            return add(img.getWidth() == w && img.getHeight() == h ? src : average(src, img.getWidth(), img.getHeight(), w, h), start, length);
        }

        boolean add(int[] argb, long start, long length) {
            if (clip == null) {
                clip = new MediaClip(w, h);
                clip.add(argb, start, length);
                last = start;
                ready.accept(clip);
                return true;
            }
            if (start - last < MIN_FRAME_MS) {
                return true;
            }
            last = start;
            return clip.add(argb, start, length);
        }

        /** YUV 4:2:0 to ARGB at the size of the clip, turned the way the phone was held. */
        int[] convert(Picture p, DemuxerTrackMeta.Orientation orientation) throws Unsupported {
            int turns = orientation == null ? 0 : switch (orientation) {
                case D_0 -> 0;
                case D_90 -> 1;
                case D_180 -> 2;
                case D_270 -> 3;
            };
            int srcW = p.getCroppedWidth();
            int srcH = p.getCroppedHeight();
            checkSize(srcW, srcH);
            if (p.getColor() != ColorSpace.YUV420 && p.getColor() != ColorSpace.YUV420J) {
                throw codec("4:4:4 or 4:2:2 color");
            }
            boolean side = (turns & 1) == 1;
            size(side ? srcH : srcW, side ? srcW : srcH);
            int outW = side ? h : w;
            int outH = side ? w : h;
            int[] out = yuv(p, srcW, srcH, outW, outH);
            return turns == 0 ? out : turn(out, outW, outH, turns);
        }
    }

    private static int[] yuv(Picture p, int srcW, int srcH, int w, int h) {
        byte[] luma = p.getPlaneData(0);
        byte[] cb = p.getPlaneData(1);
        byte[] cr = p.getPlaneData(2);
        int stride = p.getPlaneWidth(0);
        int chromaStride = p.getPlaneWidth(1);
        // Video range; HD uses other color weights than SD.
        boolean hd = Math.min(srcW, srcH) >= 720;
        float rv = hd ? 1.793f : 1.596f;
        float gu = hd ? 0.213f : 0.392f;
        float gv = hd ? 0.533f : 0.813f;
        float bu = hd ? 2.112f : 2.017f;
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            int y0 = y * srcH / h;
            int y1 = Math.max(y0 + 1, (y + 1) * srcH / h);
            for (int x = 0; x < w; x++) {
                int x0 = x * srcW / w;
                int x1 = Math.max(x0 + 1, (x + 1) * srcW / w);
                int sum = 0;
                for (int sy = y0; sy < y1; sy++) {
                    for (int i = sy * stride + x0, end = sy * stride + x1; i < end; i++) {
                        sum += luma[i];
                    }
                }
                float l = 1.164f * ((float) sum / ((x1 - x0) * (y1 - y0)) + 128 - 16); // JCodec stores every value minus 128
                int c = (y0 + y1 >> 2) * chromaStride + (x0 + x1 >> 2);
                int u = cb[c];
                int v = cr[c];
                out[y * w + x] = 0xFF000000 | clamp(l + rv * v) << 16 | clamp(l - gu * u - gv * v) << 8 | clamp(l + bu * u);
            }
        }
        return out;
    }

    private static int clamp(float v) {
        return v <= 0 ? 0 : v >= 255 ? 255 : (int) (v + 0.5f);
    }

    /** Quarter turns clockwise. */
    static int[] turn(int[] src, int w, int h, int turns) {
        int[] out = new int[src.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int to = switch (turns) {
                    case 1 -> x * h + (h - 1 - y);
                    case 2 -> (h - 1 - y) * w + (w - 1 - x);
                    default -> (w - 1 - x) * h + y;
                };
                out[to] = src[y * w + x];
            }
        }
        return out;
    }

    /** Averages the pixels that fall on each new one; see-through pixels do not darken the edges. */
    static int[] average(int[] src, int srcW, int srcH, int w, int h) {
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) {
            int y0 = (int) ((long) y * srcH / h);
            int y1 = Math.max(y0 + 1, (int) ((long) (y + 1) * srcH / h));
            for (int x = 0; x < w; x++) {
                int x0 = (int) ((long) x * srcW / w);
                int x1 = Math.max(x0 + 1, (int) ((long) (x + 1) * srcW / w));
                long a = 0;
                long r = 0;
                long g = 0;
                long b = 0;
                for (int sy = y0; sy < y1; sy++) {
                    for (int sx = x0; sx < x1; sx++) {
                        int p = src[sy * srcW + sx];
                        int pa = p >>> 24;
                        a += pa;
                        r += (long) (p >> 16 & 0xFF) * pa;
                        g += (long) (p >> 8 & 0xFF) * pa;
                        b += (long) (p & 0xFF) * pa;
                    }
                }
                if (a > 0) {
                    out[y * w + x] = (int) (a / ((long) (y1 - y0) * (x1 - x0))) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
                }
            }
        }
        return out;
    }
}
