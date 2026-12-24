package com.resurgence.client.account;

import com.sun.jna.platform.win32.Crypt32Util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Locale;

/**
 * Keeps the sign-ins. On Windows they are encrypted for this user of this computer (DPAPI, what browsers use);
 * elsewhere the file can only be read by its owner.
 */
final class Secrets {
    private Secrets() {}

    private static final String WINDOWS = "dpapi:";
    private static final String PLAIN = "plain:";
    private static final byte[] PURPOSE = "resurgence-client accounts".getBytes(StandardCharsets.UTF_8);

    private static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    /** @throws RuntimeException when Windows refuses: then nothing is written, rather than something readable */
    static String seal(String secret) {
        byte[] b = secret.getBytes(StandardCharsets.UTF_8);
        return windows() ? WINDOWS + Base64.getEncoder().encodeToString(Crypt32Util.cryptProtectData(b, PURPOSE, 0, "", null))
                : PLAIN + Base64.getEncoder().encodeToString(b);
    }

    /** Null when it was made on another computer or by another user. */
    static String open(String sealed) {
        try {
            if (sealed.startsWith(WINDOWS)) {
                return new String(Crypt32Util.cryptUnprotectData(Base64.getDecoder().decode(sealed.substring(WINDOWS.length())), PURPOSE, 0, null),
                        StandardCharsets.UTF_8);
            }
            return sealed.startsWith(PLAIN) ? new String(Base64.getDecoder().decode(sealed.substring(PLAIN.length())), StandardCharsets.UTF_8) : null;
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** Written aside and moved, and never readable for others, not even for a moment. */
    static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path part = file.resolveSibling(file.getFileName() + ".tmp");
        Files.deleteIfExists(part);
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(part, PosixFilePermissions.asFileAttribute(EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)));
        }
        Files.writeString(part, text);
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
