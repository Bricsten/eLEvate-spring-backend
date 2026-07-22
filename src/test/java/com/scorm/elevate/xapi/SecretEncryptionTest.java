package com.scorm.elevate.xapi;

import com.scorm.elevate.utils.secretEncryption.SecretEncryption;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Confirms LRS secrets are encrypted at rest and can be recovered, and that each
 * ciphertext is non-deterministic (random IV) so identical secrets do not produce
 * identical stored values.
 */
class SecretEncryptionTest {

    private final SecretEncryption encryption = new SecretEncryption("unit-test-master-secret");

    @Test
    void encryptsAndDecryptsRoundTrip() {
        String plain = "super-secret-lrs-password!";
        String cipher = encryption.encrypt(plain);
        assertThat(cipher).isNotNull().isNotEqualTo(plain);
        assertThat(encryption.decrypt(cipher)).isEqualTo(plain);
    }

    @Test
    void producesDifferentCiphertextForSamePlaintext() {
        String plain = "same-input";
        assertThat(encryption.encrypt(plain)).isNotEqualTo(encryption.encrypt(plain));
    }

    @Test
    void handlesNullAndBlankGracefully() {
        assertThat(encryption.encrypt(null)).isNull();
        assertThat(encryption.encrypt("")).isNull();
        assertThat(encryption.decrypt(null)).isNull();
    }
}
