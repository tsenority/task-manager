package com.taskmanager.dto;

import java.math.BigDecimal;

public record TaskStatisticsResponse(
        long totalTasks,
        long completedTasks,
        long pendingTasks,
        long inProgressTasks,
        long overdueTasks,
        long highPriorityTasks,
        BigDecimal completionRate) {}
