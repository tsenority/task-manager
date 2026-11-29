package com.taskmanager.dto;

import com.taskmanager.entity.Task;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.data.domain.Page;

@Schema(description = "Page of tasks matching the supplied filters.")
public record TaskPageResponse(
        @Schema(description = "Tasks on this page.")
        List<TaskResponse> content,
        @Schema(description = "Zero-based page number.")
        int page,
        @Schema(description = "Requested page size.")
        int size,
        @Schema(description = "Total matching tasks across all pages.")
        long totalElements,
        @Schema(description = "Total number of pages.")
        int totalPages,
        @Schema(description = "Number of tasks in this page.")
        int numberOfElements,
        @Schema(description = "Whether this is the first page.")
        boolean first,
        @Schema(description = "Whether this is the last page.")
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
