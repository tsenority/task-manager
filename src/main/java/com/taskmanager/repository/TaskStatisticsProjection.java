package com.taskmanager.repository;

public interface TaskStatisticsProjection {

    Long getTotalTasks();

    Long getCompletedTasks();

    Long getPendingTasks();

    Long getInProgressTasks();

    Long getOverdueTasks();

    Long getHighPriorityTasks();
}
