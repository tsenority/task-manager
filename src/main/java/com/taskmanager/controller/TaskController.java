package com.taskmanager.controller;

import com.taskmanager.dto.TaskRequest;
import com.taskmanager.dto.TaskResponse;
import com.taskmanager.entity.Task;
import com.taskmanager.service.TaskService;
import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import java.net.URI;
import java.util.List;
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
    public List<TaskResponse> getTasks(Authentication authentication) {
        return taskService.getTasks(userId(authentication)).stream()
                .map(TaskResponse::from)
                .toList();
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
