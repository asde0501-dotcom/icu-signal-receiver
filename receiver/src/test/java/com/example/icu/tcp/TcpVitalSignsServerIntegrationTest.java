package com.example.icu.tcp;

import com.example.icu.model.VitalSigns;
import com.example.icu.repository.VitalSignsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "tcp.server.bind-address=127.0.0.1",
        "tcp.server.port=0",
        "tcp.server.worker-threads=4",
        "tcp.server.client-timeout-ms=5000"
})
class TcpVitalSignsServerIntegrationTest {

    @Autowired
    private TcpVitalSignsServer server;

    @Autowired
    private VitalSignsRepository repository;

    @BeforeEach
    void clearDatabase() {
        repository.deleteAll();
    }

    @Test
    void receivesAndStoresNewlineDelimitedJsonOverTcp() throws Exception {
        String json = """
                {"deviceId":"ICU-001","systolic":118,"diastolic":76,
                 "pulse":72,"heartRate":71,"timestamp":"2026-08-30T10:15:30"}
                """.replace("\n", "");

        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", server.getPort()), 3000);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    socket.getOutputStream(), StandardCharsets.UTF_8));
            writer.write(json);
            writer.newLine();
            writer.flush();
        }

        List<VitalSigns> rows = waitForStoredRow(Duration.ofSeconds(5));
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().getDeviceId()).isEqualTo("ICU-001");
        assertThat(rows.getFirst().getSystolic()).isEqualTo(118);
        assertThat(rows.getFirst().getDiastolic()).isEqualTo(76);
        assertThat(rows.getFirst().getPulse()).isEqualTo(72);
        assertThat(rows.getFirst().getHeartRate()).isEqualTo(71);
    }

    @Test
    void handlesMultipleDeviceConnectionsConcurrently() throws Exception {
        int deviceCount = 8;
        ExecutorService devices = Executors.newFixedThreadPool(deviceCount);
        try {
            List<? extends Future<?>> jobs = java.util.stream.IntStream.rangeClosed(1, deviceCount)
                    .mapToObj(index -> devices.submit(() -> {
                        try {
                            sendLine("""
                                    {"deviceId":"ICU-%03d","systolic":120,"diastolic":80,
                                     "pulse":70,"heartRate":70}
                                    """.formatted(index).replace("\n", ""));
                        } catch (Exception exception) {
                            throw new IllegalStateException(exception);
                        }
                    }))
                    .toList();
            for (Future<?> job : jobs) {
                job.get();
            }
        } finally {
            devices.shutdownNow();
        }

        List<VitalSigns> rows = waitForRowCount(deviceCount, Duration.ofSeconds(5));
        assertThat(rows).hasSize(deviceCount);
        assertThat(rows).extracting(VitalSigns::getDeviceId).doesNotHaveDuplicates();
    }

    @Test
    void rejectsBadInputWithoutKillingTheConnection() throws Exception {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", server.getPort()), 3000);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    socket.getOutputStream(), StandardCharsets.UTF_8));
            writer.write("not-json");
            writer.newLine();
            writer.write("""
                    {"deviceId":"ICU-RECOVERED","systolic":115,"diastolic":75,
                     "pulse":68,"heartRate":69}
                    """.replace("\n", ""));
            writer.newLine();
            writer.flush();
        }

        List<VitalSigns> rows = waitForStoredRow(Duration.ofSeconds(5));
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().getDeviceId()).isEqualTo("ICU-RECOVERED");
    }

    private void sendLine(String json) throws Exception {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", server.getPort()), 3000);
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    socket.getOutputStream(), StandardCharsets.UTF_8));
            writer.write(json);
            writer.newLine();
            writer.flush();
        }
    }

    private List<VitalSigns> waitForStoredRow(Duration timeout) throws InterruptedException {
        return waitForRowCount(1, timeout);
    }

    private List<VitalSigns> waitForRowCount(int expected, Duration timeout) throws InterruptedException {
        Instant deadline = Instant.now().plus(timeout);
        List<VitalSigns> rows;
        do {
            rows = repository.findAll();
            if (rows.size() >= expected) {
                return rows;
            }
            Thread.sleep(50);
        } while (Instant.now().isBefore(deadline));
        return rows;
    }
}
