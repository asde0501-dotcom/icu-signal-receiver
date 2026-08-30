package com.example.icu.dto;

import java.time.LocalDateTime;

public record VitalSignsPayload(
        String deviceId,
        int systolic,
        int diastolic,
        int pulse,
        int heartRate,
        LocalDateTime timestamp
) {
    public void validate() {
        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("deviceId is required");
        }
        requireRange("systolic", systolic, 60, 260);
        requireRange("diastolic", diastolic, 30, 160);
        requireRange("pulse", pulse, 20, 250);
        requireRange("heartRate", heartRate, 20, 250);
        if (diastolic >= systolic) {
            throw new IllegalArgumentException("diastolic must be lower than systolic");
        }
    }

    private static void requireRange(String field, int value, int minimum, int maximum) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    field + " must be between " + minimum + " and " + maximum
            );
        }
    }
}
