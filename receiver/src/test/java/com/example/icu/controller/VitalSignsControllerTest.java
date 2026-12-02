package com.example.icu.controller;

import com.example.icu.dto.VitalSignsPayload;
import com.example.icu.model.VitalSigns;
import com.example.icu.repository.VitalSignsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:api-test;DB_CLOSE_DELAY=-1",
        "tcp.server.bind-address=127.0.0.1",
        "tcp.server.port=0"
})
@AutoConfigureMockMvc
class VitalSignsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private VitalSignsRepository repository;

    @BeforeEach
    void clearDatabase() {
        repository.deleteAll();
    }

    @Test
    void postStoresReadingAndReturns201() throws Exception {
        String json = """
                {"deviceId":"ICU-001","systolic":118,"diastolic":76,"pulse":72,"heartRate":71}
                """;

        mockMvc.perform(post("/api/vital-signs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deviceId").value("ICU-001"));

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void postRejectsOutOfRangeValueWith400() throws Exception {
        String json = """
                {"deviceId":"ICU-001","systolic":300,"diastolic":76,"pulse":72,"heartRate":71}
                """;

        mockMvc.perform(post("/api/vital-signs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("systolic")));

        assertThat(repository.count()).isZero();
    }

    @Test
    void latestHonoursLimitAndReturnsNewestFirst() throws Exception {
        for (int minute = 1; minute <= 5; minute++) {
            repository.save(storedReading("ICU-001", 60 + minute, LocalDateTime.of(2026, 1, 1, 10, minute)));
        }

        mockMvc.perform(get("/api/vital-signs/latest")
                        .param("deviceId", "ICU-001")
                        .param("limit", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].heartRate").value(65))
                .andExpect(jsonPath("$[2].heartRate").value(63));
    }

    @Test
    void latestDefaultsTo50Rows() throws Exception {
        List<VitalSigns> rows = new ArrayList<>();
        for (int minute = 0; minute < 60; minute++) {
            rows.add(storedReading("ICU-001", 70, LocalDateTime.of(2026, 1, 1, 10, minute)));
        }
        repository.saveAll(rows);

        mockMvc.perform(get("/api/vital-signs/latest").param("deviceId", "ICU-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(50));
    }

    private static VitalSigns storedReading(String deviceId, int heartRate, LocalDateTime timestamp) {
        VitalSignsPayload payload = new VitalSignsPayload(deviceId, 120, 80, 70, heartRate, timestamp);
        return new VitalSigns(payload, LocalDateTime.now());
    }
}
