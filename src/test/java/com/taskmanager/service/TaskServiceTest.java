package com.taskmanager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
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
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskStatisticsProjection statisticsProjection;

    private TaskService taskService;

    private User owner;

    @BeforeEach
    void setUp() {
        taskService = new TaskService(
                taskRepository,
                userRepository,
                Clock.fixed(Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC));
        owner = new User("owner", "owner@example.com", "password");
        owner.setId(1L);
    }

    @Test
    void getStatisticsMapsOwnerScopedAggregateAndRoundsCompletionRate() {
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.getStatisticsByUserId(
                        owner.getId(),
                        LocalDate.of(2026, 11, 28),
                        TaskStatus.COMPLETED,
                        TaskStatus.TODO,
                        TaskStatus.IN_PROGRESS,
                        TaskPriority.HIGH))
                .thenReturn(statisticsProjection);
        when(statisticsProjection.getTotalTasks()).thenReturn(6L);
        when(statisticsProjection.getCompletedTasks()).thenReturn(1L);
        when(statisticsProjection.getPendingTasks()).thenReturn(2L);
        when(statisticsProjection.getInProgressTasks()).thenReturn(3L);
        when(statisticsProjection.getOverdueTasks()).thenReturn(1L);
        when(statisticsProjection.getHighPriorityTasks()).thenReturn(4L);

        TaskStatisticsResponse result = taskService.getStatistics(owner.getId());

        assertThat(result).isEqualTo(new TaskStatisticsResponse(
                6, 1, 2, 3, 1, 4, new BigDecimal("16.67")));
        verify(taskRepository).getStatisticsByUserId(
                owner.getId(),
                LocalDate.of(2026, 11, 28),
                TaskStatus.COMPLETED,
                TaskStatus.TODO,
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH);
    }

    @Test
    void getStatisticsReturnsZeroCountsAndScaledRateWhenUserHasNoTasks() {
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.getStatisticsByUserId(
                        owner.getId(),
                        LocalDate.of(2026, 11, 28),
                        TaskStatus.COMPLETED,
                        TaskStatus.TODO,
                        TaskStatus.IN_PROGRESS,
                        TaskPriority.HIGH))
                .thenReturn(statisticsProjection);
        when(statisticsProjection.getTotalTasks()).thenReturn(0L);
        when(statisticsProjection.getCompletedTasks()).thenReturn(0L);
        when(statisticsProjection.getPendingTasks()).thenReturn(0L);
        when(statisticsProjection.getInProgressTasks()).thenReturn(0L);
        when(statisticsProjection.getOverdueTasks()).thenReturn(0L);
        when(statisticsProjection.getHighPriorityTasks()).thenReturn(0L);

        TaskStatisticsResponse result = taskService.getStatistics(owner.getId());

        assertThat(result).isEqualTo(new TaskStatisticsResponse(
                0, 0, 0, 0, 0, 0, new BigDecimal("0.00")));
    }

    @Test
    void createTaskAssignsOwnerTimestampAndDefaults() {
        // Arrange
        User suppliedOwner = new User("other", "other@example.com", "password");
        Task task = new Task("Task", "Description", null, null, null, null, suppliedOwner);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.save(task)).thenReturn(task);

        LocalDateTime beforeCreation = LocalDateTime.now();

        // Act
        Task createdTask = taskService.createTask(owner.getId(), task);
        LocalDateTime afterCreation = LocalDateTime.now();

        // Assert
        assertThat(createdTask.getUser()).isSameAs(owner);
        assertThat(createdTask.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(createdTask.getPriority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(createdTask.getCreatedAt()).isBetween(beforeCreation, afterCreation);
        verify(taskRepository).save(task);
    }

    @Test
    void createTaskPreservesProvidedStatusAndPriority() {
        // Arrange
        Task task = new Task(
                "Task", "Description", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null, null, null);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.save(task)).thenReturn(task);

        // Act
        Task createdTask = taskService.createTask(owner.getId(), task);

        // Assert
        assertThat(createdTask.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(createdTask.getPriority()).isEqualTo(TaskPriority.HIGH);
    }

    @Test
    void createTaskClearsProvidedIdToCreateANewRecord() {
        // Arrange
        Task task = new Task(
                "Task", "Description", TaskStatus.TODO, TaskPriority.MEDIUM, null, null, null);
        task.setId(500L);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.save(task)).thenReturn(task);

        // Act
        Task createdTask = taskService.createTask(owner.getId(), task);

        // Assert
        assertThat(createdTask.getId()).isNull();
        verify(taskRepository).save(task);
    }

    @Test
    void getTasksChecksUserAndQueriesOnlyThatUsersTasks() {
        // Arrange
        List<Task> tasks = List.of(taskOwnedBy(owner));
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.findAllByUser_Id(owner.getId())).thenReturn(tasks);

        // Act
        List<Task> result = taskService.getTasks(owner.getId());

        // Assert
        assertThat(result).isSameAs(tasks);
        verify(taskRepository).findAllByUser_Id(owner.getId());
    }

    @Test
    void getTaskReturnsTheOwnersTask() {
        // Arrange
        Task task = taskOwnedBy(owner);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.findByIdAndUser_Id(task.getId(), owner.getId())).thenReturn(Optional.of(task));

        // Act
        Task result = taskService.getTask(owner.getId(), task.getId());

        // Assert
        assertThat(result).isSameAs(task);
    }

    @Test
    void updateTaskReplacesEditableFieldsAndPreservesOwnershipAndCreationTime() {
        // Arrange
        Task task = taskOwnedBy(owner);
        LocalDateTime createdAt = task.getCreatedAt();
        Task replacement = new Task(
                "Updated", "Updated description", TaskStatus.COMPLETED, TaskPriority.LOW,
                LocalDate.of(2027, 1, 15), null, null);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.findByIdAndUser_Id(task.getId(), owner.getId())).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);

        // Act
        Task updatedTask = taskService.updateTask(owner.getId(), task.getId(), replacement);

        // Assert
        assertThat(updatedTask.getTitle()).isEqualTo("Updated");
        assertThat(updatedTask.getDescription()).isEqualTo("Updated description");
        assertThat(updatedTask.getStatus()).isEqualTo(TaskStatus.COMPLETED);
        assertThat(updatedTask.getPriority()).isEqualTo(TaskPriority.LOW);
        assertThat(updatedTask.getDueDate()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(updatedTask.getId()).isEqualTo(task.getId());
        assertThat(updatedTask.getUser()).isSameAs(owner);
        assertThat(updatedTask.getCreatedAt()).isEqualTo(createdAt);
        verify(taskRepository).save(task);
    }

    @Test
    void updateTaskRejectsNullStatusWithoutSaving() {
        assertInvalidReplacement(new Task(
                "Updated", "Description", null, TaskPriority.MEDIUM, null, null, null),
                "Task status is required for update");
    }

    @Test
    void updateTaskRejectsNullPriorityWithoutSaving() {
        assertInvalidReplacement(new Task(
                "Updated", "Description", TaskStatus.TODO, null, null, null, null),
                "Task priority is required for update");
    }

    @Test
    void deleteTaskDeletesOnlyTheOwnersTask() {
        // Arrange
        Task task = taskOwnedBy(owner);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.findByIdAndUser_Id(task.getId(), owner.getId())).thenReturn(Optional.of(task));

        // Act
        taskService.deleteTask(owner.getId(), task.getId());

        // Assert
        verify(taskRepository).delete(task);
    }

    @Test
    void taskOperationLogsUseSafeMetadataAndExcludeTaskContent() {
        Logger logger = (Logger) LoggerFactory.getLogger(TaskService.class);
        Level previousLevel = logger.getLevel();
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.setLevel(Level.DEBUG);
        logger.addAppender(appender);
        try {
            Task existing = taskOwnedBy(owner);
            when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
            when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
                Task saved = invocation.getArgument(0);
                if (saved.getId() == null) {
                    saved.setId(20L);
                }
                return saved;
            });
            when(taskRepository.findAllByUser_Id(owner.getId())).thenReturn(List.of(existing));
            when(taskRepository.findByIdAndUser_Id(existing.getId(), owner.getId()))
                    .thenReturn(Optional.of(existing));

            taskService.createTask(
                    owner.getId(),
                    new Task(
                            "private-title",
                            "private-description",
                            TaskStatus.TODO,
                            TaskPriority.MEDIUM,
                            null,
                            null,
                            null));
            taskService.getTasks(owner.getId());
            taskService.getTask(owner.getId(), existing.getId());
            taskService.updateTask(
                    owner.getId(),
                    existing.getId(),
                    new Task(
                            "updated-private-title",
                            "updated-private-description",
                            TaskStatus.COMPLETED,
                            TaskPriority.LOW,
                            null,
                            null,
                            null));
            taskService.deleteTask(owner.getId(), existing.getId());

            var messages = appender.list.stream()
                    .map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                    .toList();
            assertThat(messages)
                    .anyMatch(message -> message.startsWith("Task created"))
                    .anyMatch(message -> message.startsWith("Retrieved tasks"))
                    .anyMatch(message -> message.startsWith("Retrieved task"))
                    .anyMatch(message -> message.startsWith("Task updated"))
                    .anyMatch(message -> message.startsWith("Task deleted"));
            assertThat(appender.list)
                    .filteredOn(event -> event.getFormattedMessage().startsWith("Task created")
                            || event.getFormattedMessage().startsWith("Task updated")
                            || event.getFormattedMessage().startsWith("Task deleted"))
                    .allSatisfy(event -> assertThat(event.getLevel()).isEqualTo(Level.INFO));
            assertThat(appender.list)
                    .filteredOn(event -> event.getFormattedMessage().startsWith("Retrieved"))
                    .allSatisfy(event -> assertThat(event.getLevel()).isEqualTo(Level.DEBUG));
            assertThat(String.join("\n", messages))
                    .doesNotContain(
                            "owner",
                            "owner@example.com",
                            "private-title",
                            "private-description",
                            "updated-private-title",
                            "updated-private-description");
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
            appender.stop();
        }
    }

    @Test
    void operationsRejectNonexistentUserBeforeAccessingTasks() {
        // Arrange
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        // Act
        UserNotFoundException exception = assertThrows(
                UserNotFoundException.class, () -> taskService.getTasks(99L));

        // Assert
        assertThat(exception).hasMessage("User not found: 99");
        verify(taskRepository, never()).findAllByUser_Id(99L);
    }

    @Test
    void getTaskRejectsNonexistentTask() {
        // Arrange
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.findByIdAndUser_Id(10L, owner.getId())).thenReturn(Optional.empty());

        // Act / Assert
        assertThrows(TaskNotFoundException.class, () -> taskService.getTask(owner.getId(), 10L));
    }

    @Test
    void getTaskHidesWhetherTaskExistsForAnotherUser() {
        // Arrange
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.findByIdAndUser_Id(10L, owner.getId())).thenReturn(Optional.empty());

        // Act / Assert
        assertThrows(TaskNotFoundException.class, () -> taskService.getTask(owner.getId(), 10L));
    }

    @Test
    void updateTaskHidesWhetherTaskExistsForAnotherUserWithoutSaving() {
        // Arrange
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.findByIdAndUser_Id(10L, owner.getId())).thenReturn(Optional.empty());

        // Act / Assert
        assertThrows(
                TaskNotFoundException.class,
                () -> taskService.updateTask(owner.getId(), 10L, taskOwnedBy(owner)));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void deleteTaskHidesWhetherTaskExistsForAnotherUserWithoutDeleting() {
        // Arrange
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        when(taskRepository.findByIdAndUser_Id(10L, owner.getId())).thenReturn(Optional.empty());

        // Act / Assert
        assertThrows(TaskNotFoundException.class, () -> taskService.deleteTask(owner.getId(), 10L));
        verify(taskRepository, never()).delete(any(Task.class));
    }

    private void assertInvalidReplacement(Task replacement, String expectedMessage) {
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> taskService.updateTask(owner.getId(), 10L, replacement));

        assertThat(exception).hasMessage(expectedMessage);
        verify(taskRepository, never()).findByIdAndUser_Id(10L, owner.getId());
        verify(taskRepository, never()).save(any(Task.class));
    }

    private Task taskOwnedBy(User user) {
        Task task = new Task(
                "Task", "Description", TaskStatus.TODO, TaskPriority.MEDIUM,
                LocalDate.of(2026, 12, 31), LocalDateTime.of(2026, 1, 1, 12, 0), user);
        task.setId(10L);
        return task;
    }
}
