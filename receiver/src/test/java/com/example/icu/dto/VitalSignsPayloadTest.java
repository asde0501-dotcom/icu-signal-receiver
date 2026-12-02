package com.example.icu.dto;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VitalSignsPayloadTest {

    private static VitalSignsPayload reading(String deviceId, int systolic, int diastolic, int pulse, int heartRate) {
        return new VitalSignsPayload(deviceId, systolic, diastolic, pulse, heartRate, null);
    }

    @Test
    void acceptsNormalReading() {
        assertThatCode(() -> reading("ICU-001", 118, 76, 72, 71).validate())
                .doesNotThrowAnyException();
    }

    @Test
    void acceptsValuesOnTheBoundaries() {
        assertThatCode(() -> reading("ICU-001", 260, 30, 20, 250).validate())
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsBlankDeviceId() {
        assertThatThrownBy(() -> reading("  ", 118, 76, 72, 71).validate())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("deviceId");
    }

    @Test
    void rejectsSystolicAboveRange() {
        assertThatThrownBy(() -> reading("ICU-001", 261, 76, 72, 71).validate())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("systolic");
    }

    @Test
    void rejectsHeartRateBelowRange() {
        assertThatThrownBy(() -> reading("ICU-001", 118, 76, 72, 19).validate())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("heartRate");
    }

    @Test
    void rejectsDiastolicNotLowerThanSystolic() {
        assertThatThrownBy(() -> reading("ICU-001", 100, 100, 72, 71).validate())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("lower than systolic");
    }
}
