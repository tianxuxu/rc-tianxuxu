package com.rcTxx.notification.repository;

import com.rcTxx.notification.model.NotificationTask;
import com.rcTxx.notification.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificationTaskRepository extends JpaRepository<NotificationTask, Long> {

    Optional<NotificationTask> findByTaskId(String taskId);

    @Query("SELECT t FROM NotificationTask t WHERE t.status = :status AND t.nextExecuteAt <= :now ORDER BY t.nextExecuteAt ASC LIMIT :limit")
    List<NotificationTask> findPendingTasks(
            @Param("status") TaskStatus status,
            @Param("now") LocalDateTime now,
            @Param("limit") int limit);

    @Modifying
    @Query("UPDATE NotificationTask t SET t.status = 'PENDING', t.updatedAt = CURRENT_TIMESTAMP WHERE t.status = 'EXECUTING' AND t.updatedAt < :threshold")
    int resetStalledTasks(@Param("threshold") LocalDateTime threshold);

    long countByStatus(TaskStatus status);
}
