package com.taskmanager.controller;

import com.taskmanager.dto.TaskPageResponse;
import com.taskmanager.dto.TaskQuery;
import com.taskmanager.dto.TaskRequest;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.dto.TaskStatisticsResponse;
import com.taskmanager.dto.ApiProblemDetail;
import com.taskmanager.entity.Task;
import com.taskmanager.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/tasks")
@Tag(name = "Tasks", description = "JWT-protected task operations, scoped to the authenticated user.")
@SecurityRequirement(name = "bearerAuth")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    @Operation(
            summary = "Search and list tasks",
            description = "Returns only the authenticated user's tasks. Search is case-insensitive across title and "
                    + "description; blank search is ignored. Sorting uses an ID tie-breaker for stable pagination; "
                    + "tasks without a due date sort last.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Page of matching tasks.", content = @Content(
                mediaType = "application/json", schema = @Schema(implementation = TaskPageResponse.class))),
        @ApiResponse(responseCode = "400", description = "A query parameter is invalid.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "A valid JWT bearer token is required.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public TaskPageResponse getTasks(
            Authentication authentication,
            @Parameter(
                    description = "Case-insensitive match in title or description; blank is ignored (max 100 characters).",
                    schema = @Schema(maxLength = 100))
                    @RequestParam(required = false) String search,
            @Parameter(
                    description = "Filter by status: TODO, IN_PROGRESS, or COMPLETED (case-insensitive).",
                    schema = @Schema(allowableValues = {"TODO", "IN_PROGRESS", "COMPLETED"}))
                    @RequestParam(required = false) String status,
            @Parameter(
                    description = "Filter by priority: LOW, MEDIUM, or HIGH (case-insensitive).",
                    schema = @Schema(allowableValues = {"LOW", "MEDIUM", "HIGH"}))
                    @RequestParam(required = false) String priority,
            @Parameter(
                    description = "Sort field: title, createdAt (default), or dueDate.",
                    schema = @Schema(
                            defaultValue = "createdAt",
                            allowableValues = {"title", "createdAt", "dueDate"}),
                    example = "createdAt")
                    @RequestParam(required = false) String sortBy,
            @Parameter(
                    description = "Sort direction: asc or desc (default).",
                    schema = @Schema(defaultValue = "desc", allowableValues = {"asc", "desc"}),
                    example = "desc")
                    @RequestParam(required = false) String direction,
            @Parameter(
                    description = "Zero-based page number; defaults to 0 and must be non-negative.",
                    schema = @Schema(defaultValue = "0", minimum = "0"),
                    example = "0")
                    @RequestParam(required = false) String page,
            @Parameter(
                    description = "Page size; defaults to 20 and must be between 1 and 100.",
                    schema = @Schema(defaultValue = "20", minimum = "1", maximum = "100"),
                    example = "20")
                    @RequestParam(required = false) String size) {
        TaskQuery query = TaskQuery.from(search, status, priority, sortBy, direction, page, size);
        return TaskPageResponse.from(taskService.searchTasks(userId(authentication), query));
    }

    @GetMapping("/statistics")
    @Operation(
            summary = "Get dashboard statistics",
            description = "Returns counts for the authenticated user's tasks only. Overdue tasks have a due date "
                    + "before today's UTC date and are not completed. Completion rate is completed/total as a "
                    + "percentage rounded to two decimal places, or 0.00 when there are no tasks.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Current-user dashboard statistics.", content = @Content(
                mediaType = "application/json", schema = @Schema(implementation = TaskStatisticsResponse.class))),
        @ApiResponse(responseCode = "401", description = "A valid JWT bearer token is required.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public TaskStatisticsResponse getStatistics(Authentication authentication) {
        return taskService.getStatistics(userId(authentication));
    }

    @PostMapping
    @Operation(
            summary = "Create a task",
            description = "Creates a task for the authenticated user. Title is required; description is optional. "
                    + "If omitted, status defaults to TODO and priority defaults to MEDIUM.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Task created; Location identifies the new task.", content = @Content(
                mediaType = "application/json", schema = @Schema(implementation = TaskResponse.class))),
        @ApiResponse(responseCode = "400", description = "Request validation failed.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "A valid JWT bearer token is required.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public ResponseEntity<TaskResponse> createTask(
            Authentication authentication, @Valid @RequestBody TaskRequest request) {
        Task task = toTask(request);
        TaskResponse response = TaskResponse.from(taskService.createTask(userId(authentication), task));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{taskId}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{taskId}")
    @Operation(
            summary = "Get a task",
            description = "Returns a task only when it belongs to the authenticated user; foreign task IDs are reported as not found.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Task details.", content = @Content(
                mediaType = "application/json", schema = @Schema(implementation = TaskResponse.class))),
        @ApiResponse(responseCode = "401", description = "A valid JWT bearer token is required.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "Task not found for the authenticated user.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public TaskResponse getTask(Authentication authentication, @PathVariable Long taskId) {
        return TaskResponse.from(taskService.getTask(userId(authentication), taskId));
    }

    @PutMapping("/{taskId}")
    @Operation(
            summary = "Replace a task",
            description = "Updates the task owned by the authenticated user. Unlike creation, title, status, and "
                    + "priority are required for an update; description and dueDate may be omitted to clear them.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Task updated.", content = @Content(
                mediaType = "application/json", schema = @Schema(implementation = TaskResponse.class))),
        @ApiResponse(responseCode = "400", description = "Request validation failed.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "A valid JWT bearer token is required.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "Task not found for the authenticated user.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public TaskResponse updateTask(
            Authentication authentication,
            @PathVariable Long taskId,
            @Validated({Default.class, TaskRequest.Update.class}) @RequestBody TaskRequest request) {
        return TaskResponse.from(taskService.updateTask(userId(authentication), taskId, toTask(request)));
    }

    @DeleteMapping("/{taskId}")
    @Operation(
            summary = "Delete a task",
            description = "Deletes a task only when it belongs to the authenticated user.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Task deleted."),
        @ApiResponse(responseCode = "401", description = "A valid JWT bearer token is required.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "Task not found for the authenticated user.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public ResponseEntity<Void> deleteTask(Authentication authentication, @PathVariable Long taskId) {
        taskService.deleteTask(userId(authentication), taskId);
        return ResponseEntity.noContent().build();
    }

    private Long userId(Authentication authentication) {
        return Long.valueOf(authentication.getName());
    }

    private Task toTask(TaskRequest request) {
        return new Task(
                request.title(),
                request.description(),
                request.status(),
                request.priority(),
                request.dueDate(),
                null,
                null);
    }
}
