package com.taskmanager.service;

import com.taskmanager.dto.TaskQuery;
import com.taskmanager.dto.TaskStatisticsResponse;
import com.taskmanager.entity.Task;
import com.taskmanager.entity.User;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.exception.UserNotFoundException;
import com.taskmanager.repository.TaskRepository;
import com.taskmanager.repository.TaskStatisticsProjection;
import com.taskmanager.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public TaskService(TaskRepository taskRepository, UserRepository userRepository, Clock clock) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    public Task createTask(Long userId, Task task) {
        User user = requireUser(userId);
        task.setId(null);
        task.setUser(user);
        task.setCreatedAt(LocalDateTime.now());
        if (task.getStatus() == null) {
            task.setStatus(TaskStatus.TODO);
        }
        if (task.getPriority() == null) {
            task.setPriority(TaskPriority.MEDIUM);
        }
        return taskRepository.save(task);
    }

    public List<Task> getTasks(Long userId) {
        requireUser(userId);
        return taskRepository.findAllByUser_Id(userId);
    }

    public Page<Task> searchTasks(Long userId, TaskQuery taskQuery) {
        requireUser(userId);
        return taskRepository.findAll(
                com.taskmanager.repository.TaskSpecification.forUser(userId, taskQuery),
                taskQuery.pageable());
    }

    public TaskStatisticsResponse getStatistics(Long userId) {
        requireUser(userId);
        TaskStatisticsProjection statistics = taskRepository.getStatisticsByUserId(
                userId,
                LocalDate.now(clock.withZone(ZoneOffset.UTC)),
                TaskStatus.COMPLETED,
                TaskStatus.TODO,
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH);
        long totalTasks = statistics.getTotalTasks();
        long completedTasks = statistics.getCompletedTasks();
        BigDecimal completionRate = totalTasks == 0
                ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(completedTasks)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(totalTasks), 2, RoundingMode.HALF_UP);

        return new TaskStatisticsResponse(
                totalTasks,
                completedTasks,
                statistics.getPendingTasks(),
                statistics.getInProgressTasks(),
                statistics.getOverdueTasks(),
                statistics.getHighPriorityTasks(),
                completionRate);
    }

    public Task getTask(Long userId, Long taskId) {
        requireUser(userId);
        return requireOwnedTask(userId, taskId);
    }

    public Task updateTask(Long userId, Long taskId, Task replacement) {
        requireUser(userId);
        if (replacement.getStatus() == null) {
            throw new IllegalArgumentException("Task status is required for update");
        }
        if (replacement.getPriority() == null) {
            throw new IllegalArgumentException("Task priority is required for update");
        }
        Task task = requireOwnedTask(userId, taskId);
        task.setTitle(replacement.getTitle());
        task.setDescription(replacement.getDescription());
        task.setStatus(replacement.getStatus());
        task.setPriority(replacement.getPriority());
        task.setDueDate(replacement.getDueDate());
        return taskRepository.save(task);
    }

    public void deleteTask(Long userId, Long taskId) {
        requireUser(userId);
        taskRepository.delete(requireOwnedTask(userId, taskId));
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }

    private Task requireOwnedTask(Long userId, Long taskId) {
        return taskRepository.findByIdAndUser_Id(taskId, userId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));
    }
}
