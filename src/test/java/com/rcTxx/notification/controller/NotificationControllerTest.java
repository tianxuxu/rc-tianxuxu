package com.rcTxx.notification.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rcTxx.notification.controller.dto.NotificationRequest;
import com.rcTxx.notification.controller.dto.NotificationResponse;
import com.rcTxx.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void submit_validRequest_returns201() throws Exception {
        NotificationResponse response = new NotificationResponse(
                "task-001", "PENDING", 0, null,
                LocalDateTime.now(), LocalDateTime.now());
        when(notificationService.submitNotification(any())).thenReturn(response);

        NotificationRequest request = new NotificationRequest(
                "task-001", "ad_platform", "http://example.com",
                "POST", null, "{\"event\":\"test\"}");

        mockMvc.perform(post("/api/v1/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value("task-001"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void submit_missingTaskId_returns400() throws Exception {
        NotificationRequest request = new NotificationRequest(
                null, "ad_platform", null, null, null, "body");

        mockMvc.perform(post("/api/v1/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void submit_missingBody_returns400() throws Exception {
        NotificationRequest request = new NotificationRequest(
                "task-001", "ad_platform", null, null, null, null);

        mockMvc.perform(post("/api/v1/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getStatus_existing_returns200() throws Exception {
        NotificationResponse response = new NotificationResponse(
                "task-001", "SUCCESS", 1, 200,
                LocalDateTime.now(), LocalDateTime.now());
        when(notificationService.getTask("task-001")).thenReturn(Optional.of(response));

        mockMvc.perform(get("/api/v1/notifications/task-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskId").value("task-001"))
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.retryCount").value(1));
    }

    @Test
    void getStatus_notFound_returns404() throws Exception {
        when(notificationService.getTask("unknown")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/notifications/unknown"))
                .andExpect(status().isNotFound());
    }
}
