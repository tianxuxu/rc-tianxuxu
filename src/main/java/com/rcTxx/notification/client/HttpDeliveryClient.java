package com.rcTxx.notification.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rcTxx.notification.model.NotificationTask;
import com.rcTxx.notification.model.SupplierConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Component
public class HttpDeliveryClient {

    private static final Logger log = LoggerFactory.getLogger(HttpDeliveryClient.class);

    private final WebClient webClient;
    private final ObjectMapper objectMapper;

    public HttpDeliveryClient(WebClient.Builder webClientBuilder, ObjectMapper objectMapper) {
        this.webClient = webClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    public DeliveryResult deliver(NotificationTask task, SupplierConfig supplier) {
        try {
            Map<String, String> mergedHeaders = mergeHeaders(supplier.getDefaultHeaders(), task.getHeaders());

            var requestSpec = webClient.method(HttpMethod.valueOf(task.getHttpMethod().toUpperCase()))
                    .uri(task.getTargetUrl());

            for (Map.Entry<String, String> entry : mergedHeaders.entrySet()) {
                requestSpec = requestSpec.header(entry.getKey(), entry.getValue());
            }

            var response = requestSpec
                    .bodyValue(task.getBody())
                    .exchangeToMono(clientResponse -> {
                        int statusCode = clientResponse.statusCode().value();
                        return Mono.just(statusCode);
                    })
                    .block(Duration.ofMillis(supplier.getTimeoutMs()));

            if (response != null && response >= 200 && response < 300) {
                return DeliveryResult.success(response);
            } else {
                return DeliveryResult.failure(response, "Non-2xx response: " + response);
            }
        } catch (Exception e) {
            log.warn("Delivery failed for task {}: {}", task.getTaskId(), e.getMessage());
            return DeliveryResult.failure(null, e.getMessage());
        }
    }

    private Map<String, String> mergeHeaders(String supplierHeadersJson, String taskHeadersJson) {
        Map<String, String> merged = new HashMap<>();
        merged.put("Content-Type", "application/json");

        if (supplierHeadersJson != null && !supplierHeadersJson.isBlank()) {
            merged.putAll(parseHeaders(supplierHeadersJson));
        }
        if (taskHeadersJson != null && !taskHeadersJson.isBlank()) {
            merged.putAll(parseHeaders(taskHeadersJson));
        }
        return merged;
    }

    private Map<String, String> parseHeaders(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            log.warn("Failed to parse headers JSON: {}", json);
            return Map.of();
        }
    }

    public record DeliveryResult(boolean success, Integer statusCode, String errorMessage) {
        public static DeliveryResult success(int statusCode) {
            return new DeliveryResult(true, statusCode, null);
        }

        public static DeliveryResult failure(Integer statusCode, String errorMessage) {
            return new DeliveryResult(false, statusCode, errorMessage);
        }
    }
}
