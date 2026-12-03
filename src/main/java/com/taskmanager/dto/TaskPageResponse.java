package com.taskmanager.dto;

import com.taskmanager.entity.Task;
import java.util.List;
import org.springframework.data.domain.Page;

public record TaskPageResponse(
        List<TaskResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        int numberOfElements,
        boolean first,
        boolean last) {

    public static TaskPageResponse from(Page<Task> page) {
        return new TaskPageResponse(
                page.getContent().stream().map(TaskResponse::from).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.getNumberOfElements(),
                page.isFirst(),
                page.isLast());
    }
}
