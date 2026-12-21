package com.candidatehub.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiMaskerTest {

    @Test
    void maskEmail_handlesNullBlankAndValidInputs() {
        assertThat(PiiMasker.maskEmail(null)).isEqualTo("<none>");
        assertThat(PiiMasker.maskEmail("   ")).isEqualTo("<none>");
        assertThat(PiiMasker.maskEmail("a@example.com")).isEqualTo("***@example.com");
        assertThat(PiiMasker.maskEmail("alice.smith@example.com")).isEqualTo("a***@example.com");
        assertThat(PiiMasker.maskEmail("invalid")).isEqualTo("***");
    }
}
