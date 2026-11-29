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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

@Service
public class TaskService {

    private static final Logger logger = LoggerFactory.getLogger(TaskService.class);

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
        Task createdTask = taskRepository.save(task);
        logger.info("Task created (userId={}, taskId={})", userId, createdTask.getId());
        return createdTask;
    }

    public List<Task> getTasks(Long userId) {
        requireUser(userId);
        List<Task> tasks = taskRepository.findAllByUser_Id(userId);
        logger.debug("Retrieved tasks (userId={}, count={})", userId, tasks.size());
        return tasks;
    }

    public Page<Task> searchTasks(Long userId, TaskQuery taskQuery) {
        requireUser(userId);
        Page<Task> tasks = taskRepository.findAll(
                com.taskmanager.repository.TaskSpecification.forUser(userId, taskQuery),
                taskQuery.pageable());
        logger.debug("Searched tasks (userId={}, count={})", userId, tasks.getNumberOfElements());
        return tasks;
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

        TaskStatisticsResponse response = new TaskStatisticsResponse(
                totalTasks,
                completedTasks,
                statistics.getPendingTasks(),
                statistics.getInProgressTasks(),
                statistics.getOverdueTasks(),
                statistics.getHighPriorityTasks(),
                completionRate);
        logger.debug("Retrieved task statistics (userId={}, totalTasks={})", userId, totalTasks);
        return response;
    }

    public Task getTask(Long userId, Long taskId) {
        requireUser(userId);
        Task task = requireOwnedTask(userId, taskId);
        logger.debug("Retrieved task (userId={}, taskId={})", userId, taskId);
        return task;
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
        Task updatedTask = taskRepository.save(task);
        logger.info("Task updated (userId={}, taskId={})", userId, taskId);
        return updatedTask;
    }

    public void deleteTask(Long userId, Long taskId) {
        requireUser(userId);
        taskRepository.delete(requireOwnedTask(userId, taskId));
        logger.info("Task deleted (userId={}, taskId={})", userId, taskId);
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
