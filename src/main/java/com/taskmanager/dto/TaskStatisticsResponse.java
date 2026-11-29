package com.taskmanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Dashboard counts calculated only from the authenticated user's tasks.")
public record TaskStatisticsResponse(
        @Schema(description = "Count of all owned tasks.")
        long totalTasks,
        @Schema(description = "Count of completed tasks.")
        long completedTasks,
        @Schema(description = "Count of TODO tasks.")
        long pendingTasks,
        @Schema(description = "Count of in-progress tasks.")
        long inProgressTasks,
        @Schema(description = "Count of non-completed tasks whose due date is before today's UTC date.")
        long overdueTasks,
        @Schema(description = "Count of tasks with HIGH priority.")
        long highPriorityTasks,
        @Schema(description = "Completed-task percentage, rounded to two decimal places; 0.00 when totalTasks is zero.", example = "66.67")
        BigDecimal completionRate) {}
