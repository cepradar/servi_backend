package com.inventory.service;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailCredentialCipherTest {

    private static final String KEY = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    @Test
    void encryptsAndDecryptsSmtpPassword() {
        EmailCredentialCipher cipher = new EmailCredentialCipher(KEY);
        String password = "smtp-secret";

        String encrypted = cipher.encrypt(password);

        assertNotEquals(password, encrypted);
        assertEquals(password, cipher.decrypt(encrypted));
    }

    @Test
    void refusesToEncryptWithoutMasterKey() {
        EmailCredentialCipher cipher = new EmailCredentialCipher("");

        assertThrows(IllegalStateException.class, () -> cipher.encrypt("smtp-secret"));
    }

    @Test
    void rejectsMasterKeysWithInvalidLength() {
        String invalidKey = Base64.getEncoder().encodeToString("short".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        assertThrows(IllegalArgumentException.class, () -> new EmailCredentialCipher(invalidKey));
    }
}