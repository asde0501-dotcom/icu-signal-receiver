package com.example.icu.service;

import com.example.icu.dto.VitalSignsPayload;
import com.example.icu.model.VitalSigns;
import com.example.icu.repository.VitalSignsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class VitalSignsService {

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
    public List<VitalSigns> latestFor(String deviceId) {
        return repository.findTop50ByDeviceIdOrderByTimestampDesc(deviceId);
    }

    @Transactional(readOnly = true)
    public List<VitalSigns> findAll() {
        return repository.findAll();
    }
}
