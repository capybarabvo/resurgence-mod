package com.resurgence.client.media;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A picture, or the frames of a GIF or video, all of one size. The frames stay compressed in memory; one is unpacked
 * when it is about to be shown. One thread adds frames while others read the ones that are already there.
 */
public final class MediaClip {
    /** Compressed bytes of one clip. A clip that is longer plays only as far as this goes. */
    private static final long MAX_BYTES = 96L << 20;
    private static final float JPEG_QUALITY = 0.85f;

    private record Frame(byte[] data, boolean jpeg, long start) {}

    public final int width;
    public final int height;
    private final List<Frame> frames = new ArrayList<>();
    private long bytes;
    private long duration;
    private boolean complete;

    MediaClip(int width, int height) {
        this.width = width;
        this.height = height;
    }

    /** Adds a frame (ARGB) that is shown from start (ms) on. False: there is no room for more. */
    boolean add(int[] argb, long start, long length) {
        boolean opaque = true;
        for (int p : argb) {
            if (p >>> 24 != 0xFF) {
                opaque = false;
                break;
            }
        }
        byte[] data = opaque ? jpeg(argb) : deflate(argb);
        synchronized (this) {
            if (!frames.isEmpty() && bytes + data.length > MAX_BYTES) {
                return false;
            }
            frames.add(new Frame(data, opaque, start));
            bytes += data.length;
            duration = Math.max(duration, start + Math.max(1, length));
            return true;
        }
    }

    synchronized void finish() {
        complete = true;
    }

    public synchronized boolean complete() {
        return complete;
    }

    public synchronized int count() {
        return frames.size();
    }

    public synchronized long duration() {
        return duration;
    }

    public synchronized long bytes() {
        return bytes;
    }

    /** The frame to show this long (ms) after the start: in a loop, but the first time round only as far as it is loaded. */
    public synchronized int indexAt(long time) {
        if (frames.size() < 2) {
            return frames.size() - 1;
        }
        long t = complete ? Math.floorMod(time, duration) : time;
        int low = 0;
        int high = frames.size() - 1;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (frames.get(mid).start <= t) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return low;
    }

    /** Unpacks a frame: width * height ARGB pixels. */
    public int[] pixels(int index) throws IOException {
        Frame f;
        synchronized (this) {
            f = frames.get(index);
        }
        if (f.jpeg) {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(f.data));
            if (img.getType() == BufferedImage.TYPE_3BYTE_BGR) { // always, in practice: getRGB takes ten times as long
                byte[] bgr = ((DataBufferByte) img.getRaster().getDataBuffer()).getData();
                int[] out = new int[width * height];
                for (int i = 0, b = 0; i < out.length; i++, b += 3) {
                    out[i] = 0xFF000000 | (bgr[b + 2] & 0xFF) << 16 | (bgr[b + 1] & 0xFF) << 8 | bgr[b] & 0xFF;
                }
                return out;
            }
            return img.getRGB(0, 0, width, height, null, 0, width);
        }
        byte[] raw = new byte[width * height * 4];
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(f.data);
            int n = 0;
            while (n < raw.length && !inflater.finished()) {
                n += inflater.inflate(raw, n, raw.length - n);
            }
        } catch (DataFormatException e) {
            throw new IOException(e);
        } finally {
            inflater.end();
        }
        int[] out = new int[width * height];
        ByteBuffer.wrap(raw).asIntBuffer().get(out);
        return out;
    }

    private byte[] jpeg(int[] argb) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        System.arraycopy(argb, 0, ((DataBufferInt) img.getRaster().getDataBuffer()).getData(), 0, argb.length);
        ByteArrayOutputStream out = new ByteArrayOutputStream(32 << 10);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.setOutput(stream);
            writer.write(null, new IIOImage(img, null, null), param);
        } catch (IOException e) {
            throw new IllegalStateException(e); // it only writes to memory
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static byte[] deflate(int[] argb) {
        ByteBuffer raw = ByteBuffer.allocate(argb.length * 4);
        raw.asIntBuffer().put(argb);
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try {
            deflater.setInput(raw.array());
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(argb.length);
            byte[] buffer = new byte[16 << 10];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }
}
