package com.realestate.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void hashesWithUniquePerUserSaltAndVerifies() {
        String h1 = PasswordUtil.hashPassword("Admin@123");
        String h2 = PasswordUtil.hashPassword("Admin@123");

        assertNotEquals(h1, h2, "Salted hashes for identical passwords must differ");
        assertTrue(PasswordUtil.verifyPassword("Admin@123", h1));
        assertTrue(PasswordUtil.verifyPassword("Admin@123", h2));
        assertFalse(PasswordUtil.verifyPassword("WrongPass", h1));
        assertFalse(PasswordUtil.verifyPassword("", h1));
    }

    @Test
    void verifiesSeedAdminHash() {
        String seedHash = "a1b2c3d4e5f60718293a4b5c6d7e8f90:26772a011c894bad86026e5547ed5ca5bc8a4117ae9564b880d11c9cbd47ff57";
        assertTrue(PasswordUtil.verifyPassword("Admin@123", seedHash));
        assertFalse(PasswordUtil.verifyPassword("admin123", seedHash));
    }
}
