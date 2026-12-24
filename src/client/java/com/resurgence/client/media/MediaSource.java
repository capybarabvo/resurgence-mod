package com.resurgence.client.media;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds the file behind what the player typed: a path, or a link that is downloaded once and kept. */
public final class MediaSource {
    private MediaSource() {}

    private static final long MAX_DOWNLOAD = 200L << 20;
    private static final int MAX_PAGE = 1 << 20;
    /** Pages of picture sites name the picture itself in their head. */
    private static final Pattern META = Pattern.compile("<meta\\s[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern CONTENT = Pattern.compile("content\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    /** What was copied, without the quotes Windows puts around a path. */
    public static String clean(String text) {
        String s = text == null ? "" : text.strip();
        int line = s.indexOf('\n');
        if (line >= 0) {
            s = s.substring(0, line).strip();
        }
        if (s.length() > 1 && (s.startsWith("\"") && s.endsWith("\"") || s.startsWith("'") && s.endsWith("'"))) {
            s = s.substring(1, s.length() - 1);
        }
        return s;
    }

    public static boolean isLink(String source) {
        String s = source.toLowerCase(Locale.ROOT);
        return s.startsWith("http://") || s.startsWith("https://");
    }

    /** A short name for the menu. */
    public static String name(String source) {
        String s = source;
        if (isLink(s)) {
            int end = s.indexOf('?');
            s = end < 0 ? s : s.substring(0, end);
        }
        s = s.replaceAll("[/\\\\]+$", "");
        return s.substring(Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\')) + 1);
    }

    static Path open(String source, Path cache, BooleanSupplier cancelled) throws IOException {
        if (isLink(source)) {
            Path file = cache.resolve(hash(source));
            if (!Files.isRegularFile(file)) {
                download(source, file, cancelled);
            }
            return file;
        }
        try {
            Path file = source.startsWith("file:") ? Path.of(URI.create(source)) : Path.of(source);
            if (Files.isRegularFile(file)) {
                return file;
            }
        } catch (IllegalArgumentException e) {
            throw new MediaDecoder.Unsupported("This is not a file or a link");
        }
        throw new MediaDecoder.Unsupported("File not found: " + name(source));
    }

    private static void download(String link, Path file, BooleanSupplier cancelled) throws IOException {
        Files.createDirectories(file.getParent());
        Path part = file.resolveSibling(file.getFileName() + ".part");
        try (HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15)).build()) {
            URI uri = uri(link);
            for (int page = 0; ; page++) {
                HttpResponse<InputStream> response = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30))
                        .header("User-Agent", "Mozilla/5.0").header("Accept", "image/png,image/jpeg,image/gif,video/mp4,*/*;q=0.5")
                        .build(), HttpResponse.BodyHandlers.ofInputStream());
                try (InputStream in = response.body()) {
                    if (response.statusCode() != 200) {
                        throw new MediaDecoder.Unsupported("The site answered with error " + response.statusCode());
                    }
                    if (response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT).startsWith("text/html")) {
                        String found = page > 0 ? null : mediaIn(new String(in.readNBytes(MAX_PAGE), StandardCharsets.UTF_8));
                        if (found == null) {
                            throw new MediaDecoder.Unsupported("This link is a web page: copy the address of the picture or video itself");
                        }
                        uri = uri(response.uri().resolve(uri(found)).toString());
                        continue;
                    }
                    try (OutputStream out = Files.newOutputStream(part)) {
                        byte[] buffer = new byte[64 << 10];
                        long total = 0;
                        for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
                            total += n;
                            if (total > MAX_DOWNLOAD) {
                                throw new MediaDecoder.Unsupported("The file is larger than 200 MB");
                            }
                            if (cancelled.getAsBoolean()) {
                                return;
                            }
                            out.write(buffer, 0, n);
                        }
                    }
                    Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
                    return;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        } finally {
            Files.deleteIfExists(part);
        }
    }

    private static URI uri(String link) throws IOException {
        try {
            return URI.create(link.replace(" ", "%20"));
        } catch (IllegalArgumentException e) {
            throw new MediaDecoder.Unsupported("This link is not valid");
        }
    }

    /** The video (MP4 only) or picture a page describes itself with, or null. */
    static String mediaIn(String html) {
        String picture = null;
        Matcher tags = META.matcher(html);
        while (tags.find()) {
            String tag = tags.group();
            String lower = tag.toLowerCase(Locale.ROOT);
            Matcher content = CONTENT.matcher(tag);
            if (!content.find()) {
                continue;
            }
            String url = content.group(1).replace("&amp;", "&");
            if (lower.contains("\"og:video") && url.split("\\?")[0].endsWith(".mp4")) {
                return url;
            }
            if (picture == null && (lower.contains("\"og:image\"") || lower.contains("\"og:image:url\""))) {
                picture = url;
            }
        }
        return picture;
    }

    static String hash(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)), 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e); // every Java has it
        }
    }
}
