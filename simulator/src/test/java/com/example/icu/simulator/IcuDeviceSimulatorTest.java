package com.example.icu.simulator;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IcuDeviceSimulatorTest {

    @Test
    void generatedPayloadStaysWithinSupportedRanges() {
        IcuDeviceSimulator.VitalSignsSample sample = IcuDeviceSimulator.createPayload("ICU-TEST");

        assertEquals("ICU-TEST", sample.deviceId());
        assertTrue(sample.systolic() >= 105 && sample.systolic() <= 140);
        assertTrue(sample.diastolic() >= 65 && sample.diastolic() < sample.systolic());
        assertTrue(sample.pulse() >= 40 && sample.pulse() <= 103);
        assertTrue(sample.heartRate() >= 55 && sample.heartRate() <= 100);
    }
}
