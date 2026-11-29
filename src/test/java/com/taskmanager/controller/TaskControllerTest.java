package com.taskmanager.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taskmanager.entity.Task;
import com.taskmanager.entity.User;
import com.taskmanager.dto.TaskQuery;
import com.taskmanager.dto.TaskStatisticsResponse;
import com.taskmanager.enums.TaskPriority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.TestJwtSecret;
import com.taskmanager.config.SecurityConfig;
import com.taskmanager.config.JwtSecretConfiguration;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.exception.UserNotFoundException;
import com.taskmanager.service.TaskService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@WebMvcTest(
        value = TaskController.class,
        properties = "security.jwt.secret=" + TestJwtSecret.BASE64)
@Import({SecurityConfig.class, JwtSecretConfiguration.class})
@WithMockUser(username = "1")
class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService taskService;

    @Test
    void getStatisticsUsesLiteralRouteAndAuthenticatedPrincipal() throws Exception {
        when(taskService.getStatistics(1L))
                .thenReturn(new TaskStatisticsResponse(12, 3, 4, 5, 2, 6, new java.math.BigDecimal("25.00")));

        mockMvc.perform(get("/api/tasks/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(12))
                .andExpect(jsonPath("$.completedTasks").value(3))
                .andExpect(jsonPath("$.pendingTasks").value(4))
                .andExpect(jsonPath("$.inProgressTasks").value(5))
                .andExpect(jsonPath("$.overdueTasks").value(2))
                .andExpect(jsonPath("$.highPriorityTasks").value(6))
                .andExpect(jsonPath("$.completionRate").value(25.00));

        verify(taskService).getStatistics(1L);
    }

    @Test
    void getTasksReturnsTasksWithoutUserData() throws Exception {
        Task task = task(10L);
        when(taskService.searchTasks(eq(1L), any(TaskQuery.class))).thenReturn(taskPage(List.of(task)));

        MvcResult result = mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].title").value("Original task"))
                .andExpect(jsonPath("$.content[0].status").value("TODO"))
                .andExpect(jsonPath("$.content[0].priority").value("MEDIUM"))
                .andExpect(jsonPath("$.content[0].user").doesNotExist())
                .andExpect(jsonPath("$.content[0].password").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true))
                .andReturn();

        assertResponseDoesNotExposeUser(result);
        verify(taskService).searchTasks(eq(1L), any(TaskQuery.class));
    }

    @Test
    void getTasksParsesParametersAndTreatsWhitespaceSearchAsAbsent() throws Exception {
        when(taskService.searchTasks(eq(1L), any(TaskQuery.class)))
                .thenReturn(new PageImpl<>(
                        List.of(), TaskQuery.from(null, null, null, null, null, "1", "5").pageable(), 0));

        mockMvc.perform(get("/api/tasks")
                        .param("search", "   ")
                        .param("status", "in_progress")
                        .param("priority", "high")
                        .param("sortBy", "dueDate")
                        .param("direction", "asc")
                        .param("page", "1")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(5));

        ArgumentCaptor<TaskQuery> queryCaptor = ArgumentCaptor.forClass(TaskQuery.class);
        verify(taskService).searchTasks(eq(1L), queryCaptor.capture());
        TaskQuery query = queryCaptor.getValue();
        assertThat(query.search()).isNull();
        assertThat(query.status()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(query.priority()).isEqualTo(TaskPriority.HIGH);
        assertThat(query.pageable().getPageNumber()).isEqualTo(1);
        assertThat(query.pageable().getPageSize()).isEqualTo(5);
        assertThat(query.pageable().getSort().getOrderFor("dueDate").getNullHandling())
                .isEqualTo(org.springframework.data.domain.Sort.NullHandling.NULLS_LAST);
    }

    @Test
    void invalidTaskQueryParametersReturnProblemDetailBadRequest() throws Exception {
        for (String[] invalidQuery : new String[][] {
            {"search=" + "x".repeat(101), "search"},
            {"status=NOT_A_STATUS", "status"},
            {"priority=URGENT", "priority"},
            {"sortBy=password", "sortBy"},
            {"direction=sideways", "direction"},
            {"page=-1", "page"},
            {"page=not-an-integer", "page"},
            {"page=21474837&size=100", "page"},
            {"size=0", "size"},
            {"size=101", "size"}
        }) {
            mockMvc.perform(get("/api/tasks?" + invalidQuery[0]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.detail").value("Invalid task query parameters."))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value(invalidQuery[1]));
        }

        verifyNoInteractions(taskService);
    }

    @Test
    void createTaskReturnsCreatedResponseAndDelegatesOnlyEditableFields() throws Exception {
        Task savedTask = task(10L);
        when(taskService.createTask(eq(1L), any(Task.class))).thenReturn(savedTask);

        MvcResult result = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Original task",
                                  "description": "Original description",
                                  "status": "TODO",
                                  "priority": "MEDIUM",
                                  "dueDate": "2027-01-15",
                                  "id": 999,
                                  "createdAt": "2020-01-01T00:00:00",
                                  "user": {"id": 99, "password": "do-not-accept"}
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        org.hamcrest.Matchers.endsWith("/api/tasks/10")))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Original task"))
                .andExpect(jsonPath("$.createdAt").value("2026-11-27T18:00:00"))
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskService).createTask(eq(1L), taskCaptor.capture());
        assertThat(taskCaptor.getValue().getTitle()).isEqualTo("Original task");
        assertThat(taskCaptor.getValue().getDescription()).isEqualTo("Original description");
        assertThat(taskCaptor.getValue().getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(taskCaptor.getValue().getPriority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(taskCaptor.getValue().getDueDate()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(taskCaptor.getValue().getId()).isNull();
        assertThat(taskCaptor.getValue().getCreatedAt()).isNull();
        assertThat(taskCaptor.getValue().getUser()).isNull();
        assertResponseDoesNotExposeUser(result);
    }

    @Test
    void createTaskAllowsMaximumFieldLengths() throws Exception {
        when(taskService.createTask(eq(1L), any(Task.class))).thenReturn(task(10L));

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","description":"%s"}
                                """.formatted("t".repeat(100), "d".repeat(500))))
                .andExpect(status().isCreated());

        verify(taskService).createTask(eq(1L), any(Task.class));
    }

    @Test
    void createTaskAllowsOmittedOptionalFieldsAndPreservesCreateDefaults() throws Exception {
        when(taskService.createTask(eq(1L), any(Task.class))).thenReturn(task(10L));

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Optional fields\"}"))
                .andExpect(status().isCreated());

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskService).createTask(eq(1L), taskCaptor.capture());
        assertThat(taskCaptor.getValue().getDescription()).isNull();
        assertThat(taskCaptor.getValue().getDueDate()).isNull();
        assertThat(taskCaptor.getValue().getStatus()).isNull();
        assertThat(taskCaptor.getValue().getPriority()).isNull();
    }

    @Test
    void blankOrMissingTitleIsRejectedBeforeCallingService() throws Exception {
        for (String requestBody : List.of(
                "{\"title\":null}",
                "{\"title\":\"\"}",
                "{\"title\":\"   \"}")) {
            mockMvc.perform(post("/api/tasks")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[*].field").value(containsInAnyOrder("title")))
                    .andExpect(jsonPath("$.fieldErrors[0].message").value("Title must not be blank."));
        }

        verifyNoInteractions(taskService);
    }

    @Test
    void oversizedTitleAndDescriptionAreRejectedWithoutEchoingSubmittedValues() throws Exception {
        String title = "t".repeat(101);
        String description = "d".repeat(501);
        MvcResult result = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","description":"%s"}
                                """.formatted(title, description)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field")
                        .value(containsInAnyOrder("title", "description")))
                .andExpect(jsonPath("$.fieldErrors[*].message").isArray())
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain(title)
                .doesNotContain(description);
        verifyNoInteractions(taskService);
    }

    @Test
    void invalidEnumValueIsRejectedBeforeCallingService() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Valid title\",\"status\":\"NOT_A_STATUS\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid request body"))
                .andExpect(jsonPath("$.fieldErrors").isArray())
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain("NOT_A_STATUS");

        mockMvc.perform(put("/api/tasks/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Valid title",
                                  "status": "NOT_A_STATUS",
                                  "priority": "HIGH"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid request body"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());

        verifyNoInteractions(taskService);
    }

    @Test
    void getTaskReturnsTheRequestedTaskWithoutUserData() throws Exception {
        when(taskService.getTask(1L, 10L)).thenReturn(task(10L));

        MvcResult result = mockMvc.perform(get("/api/tasks/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Original task"))
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();

        assertResponseDoesNotExposeUser(result);
        verify(taskService).getTask(1L, 10L);
    }

    @Test
    void updateTaskReturnsUpdatedResponseAndDelegatesPathIdsAndEditableFields() throws Exception {
        Task updatedTask = new Task(
                "Updated task",
                "Updated description",
                TaskStatus.COMPLETED,
                TaskPriority.HIGH,
                LocalDate.of(2027, 2, 1),
                LocalDateTime.of(2026, 11, 27, 18, 0),
                user());
        updatedTask.setId(10L);
        when(taskService.updateTask(eq(1L), eq(10L), any(Task.class))).thenReturn(updatedTask);

        MvcResult result = mockMvc.perform(put("/api/tasks/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Updated task",
                                  "description": "Updated description",
                                  "status": "COMPLETED",
                                  "priority": "HIGH",
                                  "dueDate": "2027-02-01"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated task"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.user").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskService).updateTask(eq(1L), eq(10L), taskCaptor.capture());
        assertThat(taskCaptor.getValue().getTitle()).isEqualTo("Updated task");
        assertThat(taskCaptor.getValue().getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(taskCaptor.getValue().getDueDate()).isEqualTo(LocalDate.of(2027, 2, 1));
        assertThat(taskCaptor.getValue().getId()).isNull();
        assertThat(taskCaptor.getValue().getUser()).isNull();
        assertResponseDoesNotExposeUser(result);
    }

    @Test
    void deleteTaskReturnsNoContentAndDelegatesPathIds() throws Exception {
        mockMvc.perform(delete("/api/tasks/10"))
                .andExpect(status().isNoContent())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(""));

        verify(taskService).deleteTask(1L, 10L);
    }

    @Test
    void missingUserReturnsNotFound() throws Exception {
        when(taskService.searchTasks(eq(1L), any(TaskQuery.class))).thenThrow(new UserNotFoundException(1L));

        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("User not found: 1"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void missingOrUnownedTaskReturnsNotFound() throws Exception {
        when(taskService.getTask(1L, 99L)).thenThrow(new TaskNotFoundException(99L));

        mockMvc.perform(get("/api/tasks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Task not found: 99"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void invalidUpdateReturnsBadRequest() throws Exception {
        mockMvc.perform(put("/api/tasks/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "",
                                  "description": "Updated description"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Request validation failed."))
                .andExpect(jsonPath("$.fieldErrors[*].field")
                        .value(containsInAnyOrder("title", "status", "priority")));

        verifyNoInteractions(taskService);
    }

    @Test
    void malformedRequestBodyReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Invalid request body"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void unexpectedServiceFailureReturnsSanitizedInternalServerError() throws Exception {
        when(taskService.searchTasks(eq(1L), any(TaskQuery.class)))
                .thenThrow(new IllegalStateException("internal-secret-value"));

        MvcResult result = mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("internal-secret-value")
                .doesNotContain("IllegalStateException");
    }

    @Test
    void illegalArgumentMessageIsNotExposedToClient() throws Exception {
        when(taskService.searchTasks(eq(1L), any(TaskQuery.class)))
                .thenThrow(new IllegalArgumentException("internal-validation-detail"));

        MvcResult result = mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid task request."))
                .andReturn();

        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("internal-validation-detail");
    }

    @Test
    void standardSpringMvcMethodNotAllowedStatusIsPreserved() throws Exception {
        mockMvc.perform(post("/api/tasks/10"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    private Task task(Long id) {
        Task task = new Task(
                "Original task",
                "Original description",
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                LocalDate.of(2027, 1, 15),
                LocalDateTime.of(2026, 11, 27, 18, 0),
                user());
        task.setId(id);
        return task;
    }

    private PageImpl<Task> taskPage(List<Task> tasks) {
        Pageable pageable = TaskQuery.from(null, null, null, null, null, null, null).pageable();
        return new PageImpl<>(tasks, pageable, tasks.size());
    }

    private User user() {
        User user = new User("owner", "owner@example.com", "secret-password");
        user.setId(1L);
        return user;
    }

    private void assertResponseDoesNotExposeUser(MvcResult result) throws Exception {
        String response = result.getResponse().getContentAsString();
        assertThat(response).doesNotContain("secret-password");
        assertThat(response).doesNotContain("\"user\"");
        assertThat(response).doesNotContain("\"password\"");
    }
}
