package com.taskmanager.dto;

import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record TaskRequest(
        @Schema(description = "Required task title; at most 100 characters.", minLength = 1, maxLength = 100)
        @NotBlank(message = "Title must not be blank.")
        @Size(max = 100, message = "Title must not exceed 100 characters.")
        String title,
        @Schema(description = "Optional task description; at most 500 characters.", maxLength = 500)
        @Size(max = 500, message = "Description must not exceed 500 characters.")
        String description,
        @Schema(
                description = "Task status. Optional on create (defaults to TODO); required on update.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        @NotNull(groups = Update.class, message = "Status is required for updates.")
        TaskStatus status,
        @Schema(
                description = "Task priority. Optional on create (defaults to MEDIUM); required on update.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        @NotNull(groups = Update.class, message = "Priority is required for updates.")
        TaskPriority priority,
        @Schema(description = "Optional due date in ISO-8601 date format.", example = "2026-12-31")
        LocalDate dueDate) {

    public interface Update {
    }
}
