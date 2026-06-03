package com.rcTxx.notification.controller.dto;

import java.util.List;

public record BatchNotificationRequest(
        List<NotificationRequest> notifications
) {
}
