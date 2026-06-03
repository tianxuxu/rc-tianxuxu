package com.rcTxx.notification.config;

import com.rcTxx.notification.model.SupplierConfig;
import com.rcTxx.notification.repository.SupplierConfigRepository;
import com.sun.net.httpserver.HttpServer;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

@Component
@ConditionalOnProperty(name = "mock.enabled", havingValue = "true")
public class MockSupplierServer {

    private static final Logger log = LoggerFactory.getLogger(MockSupplierServer.class);

    private final int port;
    private final SupplierConfigRepository supplierConfigRepository;
    private HttpServer server;

    public MockSupplierServer(@Value("${mock.port:9090}") int port,
                              SupplierConfigRepository supplierConfigRepository) {
        this.port = port;
        this.supplierConfigRepository = supplierConfigRepository;
    }

    @PostConstruct
    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(4));

        // Always-success endpoint
        server.createContext("/callback/success", exchange -> {
            byte[] body = exchange.getRequestBody().readAllBytes();
            log.info("[MockSupplier:success] Received {} bytes", body.length);
            String response = "{\"status\":\"ok\"}";
            exchange.sendResponseHeaders(200, response.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes(StandardCharsets.UTF_8));
            }
        });

        // Random failure endpoint (30% failure rate)
        server.createContext("/callback/flaky", exchange -> {
            byte[] body = exchange.getRequestBody().readAllBytes();
            boolean fail = ThreadLocalRandom.current().nextInt(100) < 30;
            if (fail) {
                log.info("[MockSupplier:flaky] Simulating 500 error");
                String response = "{\"error\":\"internal error\"}";
                exchange.sendResponseHeaders(500, response.length());
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response.getBytes(StandardCharsets.UTF_8));
                }
            } else {
                log.info("[MockSupplier:flaky] Returning 200");
                String response = "{\"status\":\"ok\"}";
                exchange.sendResponseHeaders(200, response.length());
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response.getBytes(StandardCharsets.UTF_8));
                }
            }
        });

        // Always-fail endpoint
        server.createContext("/callback/fail", exchange -> {
            exchange.getRequestBody().readAllBytes();
            log.info("[MockSupplier:fail] Simulating 503 error");
            String response = "{\"error\":\"service unavailable\"}";
            exchange.sendResponseHeaders(503, response.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes(StandardCharsets.UTF_8));
            }
        });

        // Slow endpoint (2s delay)
        server.createContext("/callback/slow", exchange -> {
            exchange.getRequestBody().readAllBytes();
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("[MockSupplier:slow] Returning 200 after delay");
            String response = "{\"status\":\"ok\"}";
            exchange.sendResponseHeaders(200, response.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes(StandardCharsets.UTF_8));
            }
        });

        server.start();
        log.info("Mock supplier server started on port {}", port);

        initDefaultSuppliers();
    }

    private void initDefaultSuppliers() {
        createSupplierIfAbsent("ad_platform", "广告平台",
                "http://localhost:" + port + "/callback/success");
        createSupplierIfAbsent("crm_system", "CRM 系统",
                "http://localhost:" + port + "/callback/flaky");
        createSupplierIfAbsent("inventory_service", "库存服务",
                "http://localhost:" + port + "/callback/success");
        createSupplierIfAbsent("failing_service", "模拟故障服务",
                "http://localhost:" + port + "/callback/fail");

        log.info("Initialized default supplier configs for mock testing");
    }

    private void createSupplierIfAbsent(String code, String name, String url) {
        if (supplierConfigRepository.findBySupplierCode(code).isEmpty()) {
            SupplierConfig config = new SupplierConfig();
            config.setSupplierCode(code);
            config.setName(name);
            config.setBaseUrl(url);
            config.setDefaultHeaders("{\"Content-Type\":\"application/json\"}");
            config.setTimeoutMs(5000);
            config.setMaxRetries(3);
            supplierConfigRepository.save(config);
        }
    }

    @PreDestroy
    public void stop() {
        if (server != null) {
            server.stop(0);
            log.info("Mock supplier server stopped");
        }
    }
}
