package com.example.icu.repository;

import com.example.icu.model.VitalSigns;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VitalSignsRepository extends JpaRepository<VitalSigns, Long> {

    /** 某個設備最新的幾筆資料，筆數由 Pageable 決定。 */
    List<VitalSigns> findByDeviceIdOrderByTimestampDesc(String deviceId, Pageable pageable);
}
