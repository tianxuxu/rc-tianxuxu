package com.rcTxx.notification.worker;

import com.rcTxx.notification.client.HttpDeliveryClient;
import com.rcTxx.notification.client.HttpDeliveryClient.DeliveryResult;
import com.rcTxx.notification.model.NotificationTask;
import com.rcTxx.notification.model.SupplierConfig;
import com.rcTxx.notification.model.TaskStatus;
import com.rcTxx.notification.repository.NotificationTaskRepository;
import com.rcTxx.notification.repository.SupplierConfigRepository;
import com.rcTxx.notification.service.RetryStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class NotificationWorker {

    private static final Logger log = LoggerFactory.getLogger(NotificationWorker.class);

    private final NotificationTaskRepository taskRepository;
    private final SupplierConfigRepository supplierConfigRepository;
    private final HttpDeliveryClient deliveryClient;
    private final RetryStrategy retryStrategy;
    private final ExecutorService executor;
    private final int batchSize;

    public NotificationWorker(
            NotificationTaskRepository taskRepository,
            SupplierConfigRepository supplierConfigRepository,
            HttpDeliveryClient deliveryClient,
            RetryStrategy retryStrategy,
            @Value("${notification.worker.thread-pool-size:20}") int threadPoolSize,
            @Value("${notification.worker.batch-size:100}") int batchSize) {
        this.taskRepository = taskRepository;
        this.supplierConfigRepository = supplierConfigRepository;
        this.deliveryClient = deliveryClient;
        this.retryStrategy = retryStrategy;
        this.executor = Executors.newFixedThreadPool(threadPoolSize);
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${notification.worker.poll-interval-ms:2000}")
    public void pollAndDeliver() {
        List<NotificationTask> tasks = taskRepository.findPendingTasks(
                TaskStatus.PENDING, LocalDateTime.now(), batchSize);

        if (tasks.isEmpty()) {
            return;
        }

        log.debug("Polled {} tasks for delivery", tasks.size());

        for (NotificationTask task : tasks) {
            executor.submit(() -> processTask(task));
        }
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void recoverStalledTasks() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(5);
        int recovered = taskRepository.resetStalledTasks(threshold);
        if (recovered > 0) {
            log.warn("Recovered {} stalled tasks", recovered);
        }
    }

    private void processTask(NotificationTask task) {
        try {
            task.setStatus(TaskStatus.EXECUTING);
            taskRepository.save(task);

            SupplierConfig supplier = supplierConfigRepository.findBySupplierCode(task.getSupplierCode())
                    .orElse(buildDefaultSupplierConfig());

            DeliveryResult result = deliveryClient.deliver(task, supplier);

            if (result.success()) {
                task.setStatus(TaskStatus.SUCCESS);
                task.setLastResponseCode(result.statusCode());
                log.info("Delivered successfully: taskId={}, statusCode={}", task.getTaskId(), result.statusCode());
            } else {
                handleFailure(task, result);
            }

            taskRepository.save(task);
        } catch (Exception e) {
            log.error("Unexpected error processing task {}: {}", task.getTaskId(), e.getMessage(), e);
            task.setStatus(TaskStatus.PENDING);
            task.setNextExecuteAt(retryStrategy.calculateNextExecuteTime(task.getRetryCount()));
            taskRepository.save(task);
        }
    }

    private void handleFailure(NotificationTask task, DeliveryResult result) {
        task.setLastResponseCode(result.statusCode());
        task.setLastErrorMessage(truncate(result.errorMessage(), 1024));
        task.setRetryCount(task.getRetryCount() + 1);

        if (retryStrategy.shouldRetry(task.getRetryCount(), task.getMaxRetries())) {
            task.setStatus(TaskStatus.PENDING);
            task.setNextExecuteAt(retryStrategy.calculateNextExecuteTime(task.getRetryCount()));
            log.info("Task {} scheduled for retry #{}, next at {}",
                    task.getTaskId(), task.getRetryCount(), task.getNextExecuteAt());
        } else {
            task.setStatus(TaskStatus.DEAD);
            log.warn("Task {} moved to DEAD after {} retries", task.getTaskId(), task.getRetryCount());
        }
    }

    private SupplierConfig buildDefaultSupplierConfig() {
        SupplierConfig config = new SupplierConfig();
        config.setTimeoutMs(5000);
        config.setMaxRetries(5);
        return config;
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return null;
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
