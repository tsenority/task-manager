package com.taskmanager.repository;

import com.taskmanager.entity.Task;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    List<Task> findAllByUser_Id(Long userId);

    Optional<Task> findByIdAndUser_Id(Long taskId, Long userId);

    @Query("""
            select count(t) as totalTasks,
                   coalesce(sum(case when t.status = :completedStatus then 1 else 0 end), 0) as completedTasks,
                   coalesce(sum(case when t.status = :pendingStatus then 1 else 0 end), 0) as pendingTasks,
                   coalesce(sum(case when t.status = :inProgressStatus then 1 else 0 end), 0) as inProgressTasks,
                   coalesce(sum(case when t.dueDate < :today and t.status <> :completedStatus
                                     then 1 else 0 end), 0) as overdueTasks,
                   coalesce(sum(case when t.priority = :highPriority then 1 else 0 end), 0) as highPriorityTasks
            from Task t
            where t.user.id = :userId
            """)
    TaskStatisticsProjection getStatisticsByUserId(
            @Param("userId") Long userId,
            @Param("today") LocalDate today,
            @Param("completedStatus") TaskStatus completedStatus,
            @Param("pendingStatus") TaskStatus pendingStatus,
            @Param("inProgressStatus") TaskStatus inProgressStatus,
            @Param("highPriority") TaskPriority highPriority);
}
