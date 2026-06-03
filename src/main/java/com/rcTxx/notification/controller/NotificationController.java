package com.rcTxx.notification.controller;

import com.rcTxx.notification.controller.dto.BatchNotificationRequest;
import com.rcTxx.notification.controller.dto.NotificationRequest;
import com.rcTxx.notification.controller.dto.NotificationResponse;
import com.rcTxx.notification.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping
    public ResponseEntity<NotificationResponse> submit(@RequestBody NotificationRequest request) {
        if (request.taskId() == null || request.taskId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (request.supplierCode() == null || request.supplierCode().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (request.body() == null || request.body().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        NotificationResponse response = notificationService.submitNotification(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/batch")
    public ResponseEntity<List<NotificationResponse>> submitBatch(@RequestBody BatchNotificationRequest request) {
        if (request.notifications() == null || request.notifications().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        List<NotificationResponse> responses = notificationService.submitBatch(request.notifications());
        return ResponseEntity.status(HttpStatus.CREATED).body(responses);
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<NotificationResponse> getStatus(@PathVariable String taskId) {
        return notificationService.getTask(taskId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/dead/retry")
    public ResponseEntity<Map<String, Object>> retryDead(
            @RequestParam(required = false) String supplierCode) {
        int count = notificationService.retryDeadTasks(supplierCode);
        return ResponseEntity.ok(Map.of("retriedCount", count));
    }
}
