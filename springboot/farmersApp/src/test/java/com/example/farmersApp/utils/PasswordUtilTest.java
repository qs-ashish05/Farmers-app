package com.example.farmersApp.utils;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordUtilTest {

    @Test
    void hashesPasswordsWithSaltAndVerifiesThem() {
        String firstHash = PasswordUtil.hash("temporary-password");
        String secondHash = PasswordUtil.hash("temporary-password");

        assertTrue(firstHash.startsWith("pbkdf2$"));
        assertNotEquals("temporary-password", firstHash);
        assertNotEquals(firstHash, secondHash);
        assertTrue(PasswordUtil.matches("temporary-password", firstHash));
        assertFalse(PasswordUtil.matches("wrong-password", firstHash));
        assertFalse(PasswordUtil.needsRehash(firstHash));
    }

    @Test
    void verifiesLegacyPasswordsSoTheyCanBeMigratedOnLogin() throws Exception {
        String password = "legacy-password";
        String legacyHash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(password.getBytes(StandardCharsets.UTF_8)));

        assertTrue(PasswordUtil.matches(password, legacyHash));
        assertTrue(PasswordUtil.matches(password, password));
        assertTrue(PasswordUtil.needsRehash(legacyHash));
        assertTrue(PasswordUtil.needsRehash(password));
    }
}