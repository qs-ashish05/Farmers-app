package com.example.farmersApp.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PasswordUtilTest {

    @Test
    void generatesPasswordWithRequestedLength() {
        assertEquals(12, PasswordUtil.generateRandomPassword(12).length());
    }
}