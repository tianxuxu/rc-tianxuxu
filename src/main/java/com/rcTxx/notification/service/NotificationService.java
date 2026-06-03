package com.rcTxx.notification.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rcTxx.notification.controller.dto.NotificationRequest;
import com.rcTxx.notification.controller.dto.NotificationResponse;
import com.rcTxx.notification.model.NotificationTask;
import com.rcTxx.notification.model.SupplierConfig;
import com.rcTxx.notification.model.TaskStatus;
import com.rcTxx.notification.repository.NotificationTaskRepository;
import com.rcTxx.notification.repository.SupplierConfigRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationTaskRepository taskRepository;
    private final SupplierConfigRepository supplierConfigRepository;
    private final ObjectMapper objectMapper;

    public NotificationService(NotificationTaskRepository taskRepository,
                               SupplierConfigRepository supplierConfigRepository,
                               ObjectMapper objectMapper) {
        this.taskRepository = taskRepository;
        this.supplierConfigRepository = supplierConfigRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public NotificationResponse submitNotification(NotificationRequest request) {
        Optional<NotificationTask> existing = taskRepository.findByTaskId(request.taskId());
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        SupplierConfig supplier = supplierConfigRepository.findBySupplierCode(request.supplierCode())
                .orElseThrow(() -> new IllegalArgumentException("Unknown supplier: " + request.supplierCode()));

        NotificationTask task = new NotificationTask();
        task.setTaskId(request.taskId());
        task.setSupplierCode(request.supplierCode());
        task.setTargetUrl(resolveTargetUrl(request, supplier));
        task.setHttpMethod(request.method() != null ? request.method() : "POST");
        task.setHeaders(serializeHeaders(request.headers()));
        task.setBody(request.body());
        task.setMaxRetries(supplier.getMaxRetries());
        task.setNextExecuteAt(LocalDateTime.now());

        task = taskRepository.save(task);
        log.info("Notification task created: taskId={}, supplier={}", task.getTaskId(), task.getSupplierCode());
        return toResponse(task);
    }

    public List<NotificationResponse> submitBatch(List<NotificationRequest> requests) {
        return requests.stream()
                .map(this::submitNotification)
                .toList();
    }

    public Optional<NotificationResponse> getTask(String taskId) {
        return taskRepository.findByTaskId(taskId).map(this::toResponse);
    }

    @Transactional
    public int retryDeadTasks(String supplierCode) {
        // Simple: find all DEAD tasks for this supplier and reset them
        List<NotificationTask> deadTasks = taskRepository.findAll().stream()
                .filter(t -> t.getStatus() == TaskStatus.DEAD)
                .filter(t -> supplierCode == null || t.getSupplierCode().equals(supplierCode))
                .toList();

        for (NotificationTask task : deadTasks) {
            task.setStatus(TaskStatus.PENDING);
            task.setRetryCount(0);
            task.setNextExecuteAt(LocalDateTime.now());
            taskRepository.save(task);
        }
        return deadTasks.size();
    }

    private String resolveTargetUrl(NotificationRequest request, SupplierConfig supplier) {
        if (request.targetUrl() != null && !request.targetUrl().isBlank()) {
            return request.targetUrl();
        }
        if (supplier.getBaseUrl() != null && !supplier.getBaseUrl().isBlank()) {
            return supplier.getBaseUrl();
        }
        throw new IllegalArgumentException("No target URL specified and supplier has no base URL configured");
    }

    private String serializeHeaders(Map<String, String> headers) {
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(headers);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize headers", e);
        }
    }

    private NotificationResponse toResponse(NotificationTask task) {
        return new NotificationResponse(
                task.getTaskId(),
                task.getStatus().name(),
                task.getRetryCount(),
                task.getLastResponseCode(),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
