package com.taskmanager.controller;

import com.taskmanager.dto.TaskPageResponse;
import com.taskmanager.dto.TaskQuery;
import com.taskmanager.dto.TaskRequest;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.dto.TaskStatisticsResponse;
import com.taskmanager.entity.Task;
import com.taskmanager.service.TaskService;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import java.net.URI;
import org.springframework.security.core.Authentication;
import org.springframework.http.ResponseEntity;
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
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    public TaskPageResponse getTasks(
            Authentication authentication,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String sortBy,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        TaskQuery query = TaskQuery.from(search, status, priority, sortBy, direction, page, size);
        return TaskPageResponse.from(taskService.searchTasks(userId(authentication), query));
    }

    @GetMapping("/statistics")
    public TaskStatisticsResponse getStatistics(Authentication authentication) {
        return taskService.getStatistics(userId(authentication));
    }

    @PostMapping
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
    public TaskResponse getTask(Authentication authentication, @PathVariable Long taskId) {
        return TaskResponse.from(taskService.getTask(userId(authentication), taskId));
    }

    @PutMapping("/{taskId}")
    public TaskResponse updateTask(
            Authentication authentication,
            @PathVariable Long taskId,
            @Validated({Default.class, TaskRequest.Update.class}) @RequestBody TaskRequest request) {
        return TaskResponse.from(taskService.updateTask(userId(authentication), taskId, toTask(request)));
    }

    @DeleteMapping("/{taskId}")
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
