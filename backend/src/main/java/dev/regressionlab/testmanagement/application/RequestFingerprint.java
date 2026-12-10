package dev.regressionlab.testmanagement.application;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;

public final class RequestFingerprint {
    private RequestFingerprint() {
    }

    public static String of(String... fields) {
        return of(Arrays.asList(fields));
    }

    public static String of(Iterable<String> fields) {
        var digest = sha256();
        var length = ByteBuffer.allocate(Integer.BYTES);
        for (String field : fields) {
            byte[] encoded = field == null ? null : field.getBytes(StandardCharsets.UTF_8);
            length.putInt(0, encoded == null ? -1 : encoded.length);
            digest.update(length.array());
            if (encoded != null) {
                digest.update(encoded);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable.", error);
        }
    }
}
