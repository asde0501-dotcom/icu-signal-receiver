package com.example.icu.model;

import com.example.icu.dto.VitalSignsPayload;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "vital_signs", indexes = {
        @Index(name = "idx_device_timestamp", columnList = "deviceId,timestamp")
})
public class VitalSigns {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String deviceId;
    private int systolic;
    private int diastolic;
    private int pulse;
    private int heartRate;
    private LocalDateTime timestamp;

    protected VitalSigns() {
    }

    public VitalSigns(VitalSignsPayload payload, LocalDateTime receivedAt) {
        this.deviceId = payload.deviceId();
        this.systolic = payload.systolic();
        this.diastolic = payload.diastolic();
        this.pulse = payload.pulse();
        this.heartRate = payload.heartRate();
        this.timestamp = payload.timestamp() == null ? receivedAt : payload.timestamp();
    }

    public Long getId() {
        return id;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public int getSystolic() {
        return systolic;
    }

    public int getDiastolic() {
        return diastolic;
    }

    public int getPulse() {
        return pulse;
    }

    public int getHeartRate() {
        return heartRate;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
