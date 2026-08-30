package com.example.icu.tcp;

import com.example.icu.dto.VitalSignsPayload;
import com.example.icu.service.VitalSignsService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class TcpVitalSignsServer {

    private static final Logger log = LoggerFactory.getLogger(TcpVitalSignsServer.class);

    private final ObjectMapper objectMapper;
    private final VitalSignsService vitalSignsService;
    private final String bindAddress;
    private final int configuredPort;
    private final int workerThreads;
    private final int clientTimeoutMs;
    private final boolean enabled;
    private final Set<Socket> activeClients = ConcurrentHashMap.newKeySet();

    private volatile boolean running;
    private volatile ServerSocket serverSocket;
    private volatile ExecutorService clientExecutor;
    private volatile Thread acceptThread;

    public TcpVitalSignsServer(
            ObjectMapper objectMapper,
            VitalSignsService vitalSignsService,
            @Value("${tcp.server.bind-address:0.0.0.0}") String bindAddress,
            @Value("${tcp.server.port:9090}") int configuredPort,
            @Value("${tcp.server.worker-threads:16}") int workerThreads,
            @Value("${tcp.server.client-timeout-ms:60000}") int clientTimeoutMs,
            @Value("${tcp.server.enabled:true}") boolean enabled
    ) {
        this.objectMapper = objectMapper;
        this.vitalSignsService = vitalSignsService;
        this.bindAddress = bindAddress;
        this.configuredPort = configuredPort;
        this.workerThreads = workerThreads;
        this.clientTimeoutMs = clientTimeoutMs;
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        if (!enabled || running) {
            return;
        }

        try {
            ServerSocket socket = new ServerSocket();
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(bindAddress, configuredPort));
            serverSocket = socket;
            clientExecutor = Executors.newFixedThreadPool(workerThreads, namedThreadFactory());
            running = true;

            acceptThread = new Thread(this::acceptLoop, "icu-tcp-acceptor");
            acceptThread.setDaemon(true);
            acceptThread.start();
            log.info("TCP receiver listening on {}:{} with {} worker threads",
                    bindAddress, socket.getLocalPort(), workerThreads);
        } catch (IOException exception) {
            stop();
            throw new IllegalStateException("Unable to start TCP receiver", exception);
        }
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket client = serverSocket.accept();
                client.setSoTimeout(clientTimeoutMs);
                activeClients.add(client);
                log.info("TCP client connected: {}", client.getRemoteSocketAddress());
                try {
                    clientExecutor.execute(() -> handleClient(client));
                } catch (RejectedExecutionException exception) {
                    activeClients.remove(client);
                    closeQuietly(client);
                    log.warn("Worker pool is shutting down; rejecting client", exception);
                }
            } catch (SocketException exception) {
                if (running) {
                    log.error("TCP accept loop stopped unexpectedly", exception);
                }
                break;
            } catch (IOException exception) {
                if (running) {
                    log.warn("Unable to accept TCP client", exception);
                }
            }
        }
    }

    private void handleClient(Socket client) {
        try (client;
             BufferedReader reader = new BufferedReader(new InputStreamReader(
                     client.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while (running && (line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                processLine(line, client);
            }
        } catch (SocketTimeoutException exception) {
            log.info("TCP client timed out: {}", client.getRemoteSocketAddress());
        } catch (IOException exception) {
            if (running) {
                log.warn("TCP client connection failed: {}", client.getRemoteSocketAddress(), exception);
            }
        } finally {
            activeClients.remove(client);
            log.info("TCP client disconnected: {}", client.getRemoteSocketAddress());
        }
    }

    private void processLine(String line, Socket client) {
        try {
            VitalSignsPayload payload = objectMapper.readValue(line, VitalSignsPayload.class);
            vitalSignsService.process(payload);
            log.debug("Stored vital signs from {}", payload.deviceId());
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            log.warn("Rejected invalid data from {}: {}", client.getRemoteSocketAddress(), exception.getMessage());
        } catch (RuntimeException exception) {
            log.error("Backend processing failed for client {}", client.getRemoteSocketAddress(), exception);
        }
    }

    @PreDestroy
    public synchronized void stop() {
        running = false;
        closeQuietly(serverSocket);
        activeClients.forEach(this::closeQuietly);
        activeClients.clear();

        ExecutorService executor = clientExecutor;
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(3, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException exception) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        Thread thread = acceptThread;
        if (thread != null && thread != Thread.currentThread()) {
            try {
                thread.join(2000);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public int getPort() {
        ServerSocket socket = serverSocket;
        return socket == null ? -1 : socket.getLocalPort();
    }

    private ThreadFactory namedThreadFactory() {
        AtomicInteger sequence = new AtomicInteger();
        return task -> {
            Thread thread = new Thread(task, "icu-tcp-client-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }

    private void closeQuietly(ServerSocket socket) {
        if (socket != null && !socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException exception) {
                log.debug("Unable to close TCP server socket", exception);
            }
        }
    }

    private void closeQuietly(Socket socket) {
        if (socket != null && !socket.isClosed()) {
            try {
                socket.close();
            } catch (IOException exception) {
                log.debug("Unable to close TCP client socket", exception);
            }
        }
    }
}
