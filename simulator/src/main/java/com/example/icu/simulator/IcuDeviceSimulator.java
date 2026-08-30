package com.example.icu.simulator;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

public final class IcuDeviceSimulator {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper().findAndRegisterModules();

    private IcuDeviceSimulator() {
    }

    public static void main(String[] args) throws Exception {
        String host = argument(args, 0, "127.0.0.1");
        int port = Integer.parseInt(argument(args, 1, "9090"));
        int deviceCount = Integer.parseInt(argument(args, 2, "3"));
        int samplesPerDevice = Integer.parseInt(argument(args, 3, "5"));
        long intervalMs = Long.parseLong(argument(args, 4, "1000"));

        ExecutorService devices = Executors.newFixedThreadPool(deviceCount);
        List<Future<?>> jobs = new ArrayList<>();
        for (int index = 1; index <= deviceCount; index++) {
            String deviceId = "ICU-%03d".formatted(index);
            jobs.add(devices.submit(() -> runDevice(
                    host, port, deviceId, samplesPerDevice, intervalMs)));
        }

        devices.shutdown();
        for (Future<?> job : jobs) {
            job.get();
        }
        if (!devices.awaitTermination(5, TimeUnit.SECONDS)) {
            devices.shutdownNow();
        }
    }

    private static void runDevice(
            String host,
            int port,
            String deviceId,
            int samples,
            long intervalMs
    ) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 5000);
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    socket.getOutputStream(), StandardCharsets.UTF_8))) {
                for (int sample = 0; sample < samples; sample++) {
                    VitalSignsSample payload = createPayload(deviceId);
                    writer.write(OBJECT_MAPPER.writeValueAsString(payload));
                    writer.newLine();
                    writer.flush();
                    System.out.printf("%s sent sample %d: %s%n", deviceId, sample + 1, payload);
                    Thread.sleep(intervalMs);
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            throw new IllegalStateException(deviceId + " failed to send data", exception);
        }
    }

    static VitalSignsSample createPayload(String deviceId) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int systolic = random.nextInt(105, 141);
        int diastolic = random.nextInt(65, Math.min(96, systolic));
        int heartRate = random.nextInt(55, 101);
        int pulse = Math.max(40, heartRate + random.nextInt(-3, 4));
        return new VitalSignsSample(
                deviceId, systolic, diastolic, pulse, heartRate, LocalDateTime.now());
    }

    private static String argument(String[] args, int index, String defaultValue) {
        return args.length > index ? args[index] : defaultValue;
    }

    record VitalSignsSample(
            String deviceId,
            int systolic,
            int diastolic,
            int pulse,
            int heartRate,
            LocalDateTime timestamp
    ) {
    }
}
