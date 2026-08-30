package com.example.icu.repository;

import com.example.icu.model.VitalSigns;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VitalSignsRepository extends JpaRepository<VitalSigns, Long> {
    List<VitalSigns> findTop50ByDeviceIdOrderByTimestampDesc(String deviceId);
}
