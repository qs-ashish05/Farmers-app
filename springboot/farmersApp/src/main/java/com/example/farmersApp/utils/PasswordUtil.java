package com.example.farmersApp.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordUtil {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int PBKDF2_ITERATIONS = 210_000;
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int HASH_LENGTH_BITS = 256;
    private static final String HASH_PREFIX = "pbkdf2";
    private static final String PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#$";

    private PasswordUtil() {
    }

    public static String hash(String rawPassword) {
        byte[] salt = new byte[SALT_LENGTH_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        byte[] hash = deriveKey(rawPassword, salt, PBKDF2_ITERATIONS);
        return HASH_PREFIX + "$" + PBKDF2_ITERATIONS + "$"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(salt) + "$"
                + Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
    }

    public static boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }

        if (storedPassword.startsWith(HASH_PREFIX + "$")) {
            return matchesPbkdf2(rawPassword, storedPassword);
        }

        byte[] storedBytes = storedPassword.getBytes(StandardCharsets.UTF_8);
        if (storedPassword.matches("(?i)[0-9a-f]{64}")) {
            return MessageDigest.isEqual(hashLegacySha256(rawPassword), HexFormat.of().parseHex(storedPassword));
        }
        // Temporary compatibility for credentials written in clear text by older versions.
        return MessageDigest.isEqual(rawPassword.getBytes(StandardCharsets.UTF_8), storedBytes);
    }

    public static boolean needsRehash(String storedPassword) {
        return storedPassword == null || !storedPassword.startsWith(HASH_PREFIX + "$");
    }

    private static boolean matchesPbkdf2(String rawPassword, String storedPassword) {
        try {
            String[] parts = storedPassword.split("\\$", -1);
            if (parts.length != 4 || !HASH_PREFIX.equals(parts[0])) {
                return false;
            }
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < 10_000 || iterations > 2_000_000) {
                return false;
            }
            byte[] salt = Base64.getUrlDecoder().decode(parts[2]);
            byte[] expectedHash = Base64.getUrlDecoder().decode(parts[3]);
            return MessageDigest.isEqual(deriveKey(rawPassword, salt, iterations), expectedHash);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static byte[] deriveKey(String rawPassword, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(rawPassword.toCharArray(), salt, iterations, HASH_LENGTH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to derive password hash", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static byte[] hashLegacySha256(String rawPassword) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(rawPassword.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not found", e);
        }
    }

    public static String generateRandomPassword(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(PASSWORD_CHARS.charAt(SECURE_RANDOM.nextInt(PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }

    /**
     * Generates a unique 6-digit user id in range 100000-999999.
     */
    public static String generateSixDigitUserId(java.util.function.Predicate<String> existsCheck) {
        for (int attempt = 0; attempt < 100; attempt++) {
            int value = 100000 + SECURE_RANDOM.nextInt(900000);
            String userId = String.valueOf(value);
            if (!existsCheck.test(userId)) {
                return userId;
            }
        }
        throw new RuntimeException("Unable to generate a unique 6-digit user id");
    }

    public static String generateRefId(String prefix) {
        return prefix + System.currentTimeMillis() + SECURE_RANDOM.nextInt(1000);
    }
}
