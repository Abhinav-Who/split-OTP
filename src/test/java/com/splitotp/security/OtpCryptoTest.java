package com.splitotp.security;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class OtpCryptoTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    private final OtpHasher hasher = new OtpHasher("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");

    @Test
    void generatesUniformlyBoundedNumbersAndPreservesLeadingZeros() {
        var random = mock(SecureRandom.class);
        when(random.nextInt(100_000_000)).thenReturn(1, 99_999_999);
        var generator = new OtpGenerator(random);
        assertThat(generator.generate()).isEqualTo("00000001");
        assertThat(generator.generate()).isEqualTo("99999999");
    }

    @Test
    void computesKnownMacAndBindsItToAllInputs() {
        byte[] mac = hasher.hash(7, ID, "00001234");
        assertThat(HexFormat.of().formatHex(mac)).isEqualTo("cb7fa62c7a164e7532e2a618b62c71aba6a3f2cb97770e434f65a576eeaa463e");
        assertThat(hasher.matches(mac, 7, ID, "00001234")).isTrue();
        assertThat(hasher.matches(mac, 8, ID, "00001234")).isFalse();
        assertThat(hasher.matches(mac, 7, ID.replace("0001", "0002"), "00001234")).isFalse();
        assertThat(hasher.matches(mac, 7, ID, "00001235")).isFalse();
    }

    @Test
    void rejectsInvalidKeyEncodingAndSize() {
        assertThatThrownBy(() -> new OtpHasher("!!!")).hasMessageContaining("base64");
        assertThatThrownBy(() -> new OtpHasher("AA==")).hasMessageContaining("32 random bytes");
    }
}
