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
        for (String field : fields) {
            addField(digest, field == null ? null : field.getBytes(StandardCharsets.UTF_8));
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    public static String ofUpload(byte[] file, String buildUrl) {
        var digest = sha256();
        addField(digest, file);
        addField(digest, buildUrl == null ? null : buildUrl.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void addField(MessageDigest digest, byte[] data) {
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(data == null ? -1 : data.length).array());
        if (data != null) {
            digest.update(data);
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable.", error);
        }
    }
}
