package com.rcTxx.notification.controller.dto;

import java.util.Map;

public record NotificationRequest(
        String taskId,
        String supplierCode,
        String targetUrl,
        String method,
        Map<String, String> headers,
        String body
) {
}
