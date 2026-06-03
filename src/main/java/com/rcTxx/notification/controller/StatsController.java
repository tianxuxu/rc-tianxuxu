package com.rcTxx.notification.controller;

import com.rcTxx.notification.model.TaskStatus;
import com.rcTxx.notification.repository.NotificationTaskRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/stats")
public class StatsController {

    private final NotificationTaskRepository taskRepository;

    public StatsController(NotificationTaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    @GetMapping
    public Map<String, Long> getStats() {
        return Map.of(
                "pending", taskRepository.countByStatus(TaskStatus.PENDING),
                "executing", taskRepository.countByStatus(TaskStatus.EXECUTING),
                "success", taskRepository.countByStatus(TaskStatus.SUCCESS),
                "failed", taskRepository.countByStatus(TaskStatus.FAILED),
                "dead", taskRepository.countByStatus(TaskStatus.DEAD),
                "total", taskRepository.count()
        );
    }
}
