package com.rcTxx.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rcTxx.notification.controller.dto.NotificationRequest;
import com.rcTxx.notification.controller.dto.NotificationResponse;
import com.rcTxx.notification.model.NotificationTask;
import com.rcTxx.notification.model.SupplierConfig;
import com.rcTxx.notification.model.TaskStatus;
import com.rcTxx.notification.repository.NotificationTaskRepository;
import com.rcTxx.notification.repository.SupplierConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationTaskRepository taskRepository;

    @Mock
    private SupplierConfigRepository supplierConfigRepository;

    private NotificationService service;

    @BeforeEach
    void setUp() {
        service = new NotificationService(taskRepository, supplierConfigRepository, new ObjectMapper());
    }

    @Test
    void submitNotification_newTask_createsAndReturnsPending() {
        NotificationRequest request = new NotificationRequest(
                "task-001", "ad_platform", "http://example.com/cb",
                "POST", Map.of("X-Key", "val"), "{\"event\":\"signup\"}");

        SupplierConfig supplier = new SupplierConfig();
        supplier.setSupplierCode("ad_platform");
        supplier.setBaseUrl("http://default.com");
        supplier.setMaxRetries(3);

        when(taskRepository.findByTaskId("task-001")).thenReturn(Optional.empty());
        when(supplierConfigRepository.findBySupplierCode("ad_platform")).thenReturn(Optional.of(supplier));
        when(taskRepository.save(any())).thenAnswer(inv -> {
            NotificationTask t = inv.getArgument(0);
            t.setId(1L);
            return t;
        });

        NotificationResponse response = service.submitNotification(request);

        assertEquals("task-001", response.taskId());
        assertEquals("PENDING", response.status());

        ArgumentCaptor<NotificationTask> captor = ArgumentCaptor.forClass(NotificationTask.class);
        verify(taskRepository).save(captor.capture());
        NotificationTask saved = captor.getValue();
        assertEquals("http://example.com/cb", saved.getTargetUrl());
        assertEquals(3, saved.getMaxRetries());
    }

    @Test
    void submitNotification_duplicateTaskId_returnsExisting() {
        NotificationTask existing = new NotificationTask();
        existing.setTaskId("task-001");
        existing.setStatus(TaskStatus.SUCCESS);

        when(taskRepository.findByTaskId("task-001")).thenReturn(Optional.of(existing));

        NotificationRequest request = new NotificationRequest(
                "task-001", "ad_platform", null, null, null, "body");

        NotificationResponse response = service.submitNotification(request);

        assertEquals("task-001", response.taskId());
        assertEquals("SUCCESS", response.status());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void submitNotification_unknownSupplier_throwsException() {
        when(taskRepository.findByTaskId("task-002")).thenReturn(Optional.empty());
        when(supplierConfigRepository.findBySupplierCode("unknown")).thenReturn(Optional.empty());

        NotificationRequest request = new NotificationRequest(
                "task-002", "unknown", null, null, null, "body");

        assertThrows(IllegalArgumentException.class, () -> service.submitNotification(request));
    }

    @Test
    void submitNotification_noTargetUrlAndNoBaseUrl_throwsException() {
        SupplierConfig supplier = new SupplierConfig();
        supplier.setSupplierCode("no_url");
        supplier.setMaxRetries(3);

        when(taskRepository.findByTaskId("task-003")).thenReturn(Optional.empty());
        when(supplierConfigRepository.findBySupplierCode("no_url")).thenReturn(Optional.of(supplier));

        NotificationRequest request = new NotificationRequest(
                "task-003", "no_url", null, null, null, "body");

        assertThrows(IllegalArgumentException.class, () -> service.submitNotification(request));
    }

    @Test
    void submitNotification_usesSupplierBaseUrl_whenNoTargetUrl() {
        SupplierConfig supplier = new SupplierConfig();
        supplier.setSupplierCode("ad_platform");
        supplier.setBaseUrl("http://supplier-default.com/api");
        supplier.setMaxRetries(5);

        when(taskRepository.findByTaskId("task-004")).thenReturn(Optional.empty());
        when(supplierConfigRepository.findBySupplierCode("ad_platform")).thenReturn(Optional.of(supplier));
        when(taskRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        NotificationRequest request = new NotificationRequest(
                "task-004", "ad_platform", null, null, null, "body");

        service.submitNotification(request);

        ArgumentCaptor<NotificationTask> captor = ArgumentCaptor.forClass(NotificationTask.class);
        verify(taskRepository).save(captor.capture());
        assertEquals("http://supplier-default.com/api", captor.getValue().getTargetUrl());
    }

    @Test
    void getTask_existing_returnsResponse() {
        NotificationTask task = new NotificationTask();
        task.setTaskId("task-005");
        task.setStatus(TaskStatus.EXECUTING);
        task.setRetryCount(2);

        when(taskRepository.findByTaskId("task-005")).thenReturn(Optional.of(task));

        Optional<NotificationResponse> result = service.getTask("task-005");
        assertTrue(result.isPresent());
        assertEquals("EXECUTING", result.get().status());
        assertEquals(2, result.get().retryCount());
    }

    @Test
    void getTask_nonExisting_returnsEmpty() {
        when(taskRepository.findByTaskId("nope")).thenReturn(Optional.empty());
        assertTrue(service.getTask("nope").isEmpty());
    }
}
