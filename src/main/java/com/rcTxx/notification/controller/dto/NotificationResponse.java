package com.rcTxx.notification.controller.dto;

import java.time.LocalDateTime;

public record NotificationResponse(
        String taskId,
        String status,
        int retryCount,
        Integer lastResponseCode,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
