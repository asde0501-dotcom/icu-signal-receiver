package com.example.icu.service;

import com.example.icu.dto.VitalSignsPayload;
import com.example.icu.model.VitalSigns;
import com.example.icu.repository.VitalSignsRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class VitalSignsService {

    public static final int DEFAULT_LATEST_LIMIT = 50;
    public static final int MAX_LATEST_LIMIT = 500;

    private final VitalSignsRepository repository;

    public VitalSignsService(VitalSignsRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public VitalSigns process(VitalSignsPayload payload) {
        payload.validate();
        VitalSigns entity = new VitalSigns(payload, LocalDateTime.now());
        return repository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<VitalSigns> latestFor(String deviceId, int limit) {
        int size = Math.min(Math.max(limit, 1), MAX_LATEST_LIMIT);
        return repository.findByDeviceIdOrderByTimestampDesc(deviceId, PageRequest.of(0, size));
    }

    @Transactional(readOnly = true)
    public List<VitalSigns> findAll() {
        return repository.findAll();
    }
}
