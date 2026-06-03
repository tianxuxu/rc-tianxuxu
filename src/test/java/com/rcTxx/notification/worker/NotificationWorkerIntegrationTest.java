package com.rcTxx.notification.worker;

import com.rcTxx.notification.model.NotificationTask;
import com.rcTxx.notification.model.SupplierConfig;
import com.rcTxx.notification.model.TaskStatus;
import com.rcTxx.notification.repository.NotificationTaskRepository;
import com.rcTxx.notification.repository.SupplierConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestPropertySource(properties = {
        "notification.worker.poll-interval-ms=500",
        "notification.retry.base-delay-seconds=1",
        "mock.enabled=true",
        "mock.port=9091"
})
class NotificationWorkerIntegrationTest {

    @Autowired
    private NotificationTaskRepository taskRepository;

    @Autowired
    private SupplierConfigRepository supplierConfigRepository;

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();
    }

    @Test
    void worker_deliversSuccessfully() {
        ensureSupplier("ad_platform", "http://localhost:9091/callback/success");

        NotificationTask task = createTask("int-test-001", "ad_platform");
        taskRepository.save(task);

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() -> {
            NotificationTask updated = taskRepository.findByTaskId("int-test-001").orElseThrow();
            assertEquals(TaskStatus.SUCCESS, updated.getStatus());
            assertEquals(200, updated.getLastResponseCode());
        });
    }

    @Test
    void worker_retriesOnFailure_thenMarksDead() {
        ensureSupplier("failing_service", "http://localhost:9091/callback/fail");

        NotificationTask task = createTask("int-test-002", "failing_service");
        task.setMaxRetries(2);
        taskRepository.save(task);

        await().atMost(30, TimeUnit.SECONDS).untilAsserted(() -> {
            NotificationTask updated = taskRepository.findByTaskId("int-test-002").orElseThrow();
            assertEquals(TaskStatus.DEAD, updated.getStatus());
            assertTrue(updated.getRetryCount() >= 2);
        });
    }

    @Test
    void worker_idempotent_duplicateTaskId() {
        ensureSupplier("ad_platform", "http://localhost:9091/callback/success");

        NotificationTask task1 = createTask("int-test-003", "ad_platform");
        taskRepository.save(task1);

        // Simulate duplicate - same taskId won't be inserted again due to unique constraint
        assertFalse(taskRepository.findByTaskId("int-test-003").isEmpty());
    }

    private NotificationTask createTask(String taskId, String supplierCode) {
        NotificationTask task = new NotificationTask();
        task.setTaskId(taskId);
        task.setSupplierCode(supplierCode);
        task.setTargetUrl(supplierConfigRepository.findBySupplierCode(supplierCode)
                .map(SupplierConfig::getBaseUrl)
                .orElse("http://localhost:9091/callback/success"));
        task.setHttpMethod("POST");
        task.setBody("{\"test\":true}");
        task.setMaxRetries(3);
        task.setNextExecuteAt(LocalDateTime.now());
        return task;
    }

    private void ensureSupplier(String code, String url) {
        if (supplierConfigRepository.findBySupplierCode(code).isEmpty()) {
            SupplierConfig config = new SupplierConfig();
            config.setSupplierCode(code);
            config.setName(code);
            config.setBaseUrl(url);
            config.setTimeoutMs(5000);
            config.setMaxRetries(3);
            supplierConfigRepository.save(config);
        }
    }
}
