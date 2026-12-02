package com.example.icu.controller;

import com.example.icu.dto.VitalSignsPayload;
import com.example.icu.model.VitalSigns;
import com.example.icu.service.VitalSignsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/vital-signs")
public class VitalSignsController {

    private final VitalSignsService service;

    public VitalSignsController(VitalSignsService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<VitalSigns> receive(@RequestBody VitalSignsPayload payload) {
        VitalSigns saved = service.process(payload);
        return ResponseEntity.created(URI.create("/api/vital-signs/" + saved.getId())).body(saved);
    }

    @GetMapping
    public List<VitalSigns> findAll() {
        return service.findAll();
    }

    @GetMapping("/latest")
    public List<VitalSigns> latest(@RequestParam String deviceId,
                                   @RequestParam(defaultValue = "" + VitalSignsService.DEFAULT_LATEST_LIMIT) int limit) {
        return service.latestFor(deviceId, limit);
    }
}
