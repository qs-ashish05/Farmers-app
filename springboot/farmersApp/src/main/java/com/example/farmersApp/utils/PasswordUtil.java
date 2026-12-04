package com.example.farmersApp.utils;

import java.security.SecureRandom;

public final class PasswordUtil {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789@#$";

    private PasswordUtil() {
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
