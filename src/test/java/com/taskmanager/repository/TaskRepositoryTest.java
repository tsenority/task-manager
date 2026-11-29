package com.taskmanager.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.taskmanager.dto.TaskQuery;
import com.taskmanager.entity.Task;
import com.taskmanager.entity.User;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.repository.TaskSpecification;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class TaskRepositoryTest {

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void findAllByUserIdReturnsOnlyTasksOwnedByRequestedUser() {
        // Arrange
        User firstUser = userRepository.saveAndFlush(new User("first", "first@example.com", "password"));
        User secondUser = userRepository.saveAndFlush(new User("second", "second@example.com", "password"));
        Task firstUsersTask = taskRepository.saveAndFlush(createTask("First user's task", firstUser));
        Task secondUsersTask = taskRepository.saveAndFlush(createTask("Second user's task", secondUser));

        // Act
        List<Task> firstUsersTasks = taskRepository.findAllByUser_Id(firstUser.getId());
        List<Task> secondUsersTasks = taskRepository.findAllByUser_Id(secondUser.getId());
        List<Task> tasksWithoutOwner = taskRepository.findAllByUser_Id(Long.MAX_VALUE);

        // Assert
        assertThat(firstUsersTasks).containsExactly(firstUsersTask).doesNotContain(secondUsersTask);
        assertThat(secondUsersTasks).containsExactly(secondUsersTask).doesNotContain(firstUsersTask);
        assertThat(tasksWithoutOwner).isEmpty();
    }

    @Test
    void findByIdAndUserIdReturnsOwnedTaskAndEmptyForMissingOrOtherUsersTask() {
        // Arrange
        User firstUser = userRepository.saveAndFlush(new User("owner", "owner@example.com", "password"));
        User secondUser = userRepository.saveAndFlush(new User("other", "other@example.com", "password"));
        Task firstUsersTask = taskRepository.saveAndFlush(createTask("Owned task", firstUser));
        Task secondUsersTask = taskRepository.saveAndFlush(createTask("Other user's task", secondUser));

        // Act
        var ownedTask = taskRepository.findByIdAndUser_Id(firstUsersTask.getId(), firstUser.getId());
        var otherUsersTask = taskRepository.findByIdAndUser_Id(secondUsersTask.getId(), firstUser.getId());
        var missingTask = taskRepository.findByIdAndUser_Id(Long.MAX_VALUE, firstUser.getId());

        // Assert
        assertThat(ownedTask).contains(firstUsersTask);
        assertThat(otherUsersTask).isEmpty();
        assertThat(missingTask).isEmpty();
    }

    @Test
    void specificationCombinesSearchAndFiltersAndScopesBothRowsAndCountToOwner() {
        User owner = saveUser("spec-owner");
        User other = saveUser("spec-other");
        taskRepository.saveAndFlush(createTask(
                "Release review", "Plan", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now(), owner));
        taskRepository.saveAndFlush(createTask(
                "Planning", "Release notes", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now(), owner));
        taskRepository.saveAndFlush(createTask(
                "Release other", "Plan", TaskStatus.TODO, TaskPriority.HIGH, LocalDate.now(), owner));
        taskRepository.saveAndFlush(createTask(
                "Release foreign", "Plan", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.now(), other));

        TaskQuery query = TaskQuery.from(
                "  rElEaSe  ", "in_progress", "HIGH", null, null, null, null);
        Page<Task> result = taskRepository.findAll(TaskSpecification.forUser(owner.getId(), query), query.pageable());

        assertThat(result.getContent())
                .extracting(Task::getTitle)
                .containsExactlyInAnyOrder("Release review", "Planning");
        assertThat(result.getContent()).allMatch(task -> task.getUser().getId().equals(owner.getId()));
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void searchEscapesLikeWildcardsAndEscapeCharacter() {
        User owner = saveUser("wildcard-owner");
        taskRepository.saveAndFlush(createTask(
                "literal %_ marker", null, TaskStatus.TODO, TaskPriority.LOW, LocalDate.now(), owner));
        taskRepository.saveAndFlush(createTask(
                "literal XX marker", null, TaskStatus.TODO, TaskPriority.LOW, LocalDate.now(), owner));
        taskRepository.saveAndFlush(createTask(
                "literal \\ marker", null, TaskStatus.TODO, TaskPriority.LOW, LocalDate.now(), owner));

        TaskQuery wildcardQuery = TaskQuery.from("%_", null, null, null, null, null, null);
        TaskQuery escapeQuery = TaskQuery.from("\\", null, null, null, null, null, null);
        Page<Task> wildcardResults = taskRepository.findAll(
                TaskSpecification.forUser(owner.getId(), wildcardQuery), wildcardQuery.pageable());
        Page<Task> escapeResults = taskRepository.findAll(
                TaskSpecification.forUser(owner.getId(), escapeQuery), escapeQuery.pageable());

        assertThat(wildcardResults.getContent()).extracting(Task::getTitle).containsExactly("literal %_ marker");
        assertThat(escapeResults.getContent()).extracting(Task::getTitle).containsExactly("literal \\ marker");
    }

    @Test
    void dueDateSortPlacesNullsLastInBothDirectionsAndBreaksTiesById() {
        User owner = saveUser("due-sort-owner");
        Task later = taskRepository.saveAndFlush(createTask(
                "Later", null, TaskStatus.TODO, TaskPriority.LOW, LocalDate.of(2027, 2, 1), owner));
        Task noDue = taskRepository.saveAndFlush(createTask(
                "No due", null, TaskStatus.TODO, TaskPriority.LOW, null, owner));
        Task earlier = taskRepository.saveAndFlush(createTask(
                "Earlier", null, TaskStatus.TODO, TaskPriority.LOW, LocalDate.of(2027, 1, 1), owner));
        Task sameDateLaterId = taskRepository.saveAndFlush(createTask(
                "Same date", null, TaskStatus.TODO, TaskPriority.LOW, LocalDate.of(2027, 2, 1), owner));

        TaskQuery ascending = TaskQuery.from(null, null, null, "dueDate", "asc", null, null);
        TaskQuery descending = TaskQuery.from(null, null, null, "dueDate", "desc", null, null);
        Page<Task> ascendingResult =
                taskRepository.findAll(TaskSpecification.forUser(owner.getId(), ascending), ascending.pageable());
        Page<Task> descendingResult =
                taskRepository.findAll(TaskSpecification.forUser(owner.getId(), descending), descending.pageable());

        assertThat(ascendingResult.getContent())
                .containsExactly(earlier, later, sameDateLaterId, noDue);
        assertThat(descendingResult.getContent())
                .containsExactly(sameDateLaterId, later, earlier, noDue);
    }

    @Test
    void specificationPaginationReturnsOwnerScopedCountsAcrossPages() {
        User owner = saveUser("paged-owner");
        User other = saveUser("paged-other");
        taskRepository.saveAndFlush(createTask("Alpha", null, TaskStatus.TODO, TaskPriority.LOW, null, owner));
        taskRepository.saveAndFlush(createTask("Bravo", null, TaskStatus.TODO, TaskPriority.LOW, null, owner));
        taskRepository.saveAndFlush(createTask("Charlie", null, TaskStatus.TODO, TaskPriority.LOW, null, other));

        TaskQuery query = TaskQuery.from(null, null, null, "title", "asc", "1", "1");
        Page<Task> result = taskRepository.findAll(TaskSpecification.forUser(owner.getId(), query), query.pageable());

        assertThat(result.getContent()).extracting(Task::getTitle).containsExactly("Bravo");
        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getTotalPages()).isEqualTo(2);
        assertThat(result.getNumber()).isEqualTo(1);
    }

    @Test
    void statisticsAggregateIsOwnerScopedAndHandlesOverdueBoundariesAndEmptyUsers() {
        LocalDate today = LocalDate.of(2026, 11, 28);
        User owner = saveUser("statistics-owner");
        User other = saveUser("statistics-other");
        User empty = saveUser("statistics-empty");
        taskRepository.saveAndFlush(createTask(
                "Pending overdue", null, TaskStatus.TODO, TaskPriority.HIGH, today.minusDays(1), owner));
        taskRepository.saveAndFlush(createTask(
                "In progress due today", null, TaskStatus.IN_PROGRESS, TaskPriority.HIGH, today, owner));
        taskRepository.saveAndFlush(createTask(
                "Completed overdue", null, TaskStatus.COMPLETED, TaskPriority.HIGH, today.minusDays(1), owner));
        taskRepository.saveAndFlush(createTask(
                "Pending without due date", null, TaskStatus.TODO, TaskPriority.LOW, null, owner));
        taskRepository.saveAndFlush(createTask(
                "Other user's task", null, TaskStatus.TODO, TaskPriority.HIGH, today.minusDays(1), other));

        var statistics = taskRepository.getStatisticsByUserId(
                owner.getId(),
                today,
                TaskStatus.COMPLETED,
                TaskStatus.TODO,
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH);
        var emptyStatistics = taskRepository.getStatisticsByUserId(
                empty.getId(),
                today,
                TaskStatus.COMPLETED,
                TaskStatus.TODO,
                TaskStatus.IN_PROGRESS,
                TaskPriority.HIGH);

        assertThat(statistics.getTotalTasks()).isEqualTo(4L);
        assertThat(statistics.getCompletedTasks()).isEqualTo(1L);
        assertThat(statistics.getPendingTasks()).isEqualTo(2L);
        assertThat(statistics.getInProgressTasks()).isEqualTo(1L);
        assertThat(statistics.getOverdueTasks()).isEqualTo(1L);
        assertThat(statistics.getHighPriorityTasks()).isEqualTo(3L);
        assertThat(emptyStatistics.getTotalTasks()).isZero();
        assertThat(emptyStatistics.getCompletedTasks()).isZero();
        assertThat(emptyStatistics.getPendingTasks()).isZero();
        assertThat(emptyStatistics.getInProgressTasks()).isZero();
        assertThat(emptyStatistics.getOverdueTasks()).isZero();
        assertThat(emptyStatistics.getHighPriorityTasks()).isZero();
    }

    private User saveUser(String prefix) {
        return userRepository.saveAndFlush(new User(prefix, prefix + "@example.com", "password"));
    }

    private Task createTask(String title, User user) {
        return createTask(title, "Repository test task", TaskStatus.TODO, TaskPriority.MEDIUM, LocalDate.of(2026, 12, 31), user);
    }

    private Task createTask(
            String title, String description, TaskStatus status, TaskPriority priority, LocalDate dueDate, User user) {
        return new Task(
                title,
                description,
                status,
                priority,
                dueDate,
                LocalDateTime.of(2026, 1, 1, 12, 0),
                user);
    }
}
