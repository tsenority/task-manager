package com.taskmanager.dto;

import com.taskmanager.entity.Task;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "Task representation. A task is visible only to its owner.")
public record TaskResponse(
        @Schema(description = "Task identifier.")
        Long id,
        @Schema(description = "Task title.")
        String title,
        @Schema(description = "Task description.")
        String description,
        @Schema(description = "Task status.")
        TaskStatus status,
        @Schema(description = "Task priority.")
        TaskPriority priority,
        @Schema(description = "Due date, if set.")
        LocalDate dueDate,
        @Schema(description = "Task creation timestamp.")
        LocalDateTime createdAt) {

    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                task.getCreatedAt());
    }
}
