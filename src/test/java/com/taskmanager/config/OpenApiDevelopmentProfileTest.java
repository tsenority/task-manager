package com.taskmanager.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.taskmanager.TestJwtSecret;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "security.jwt.secret=" + TestJwtSecret.BASE64)
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@ActiveProfiles("dev")
class OpenApiDevelopmentProfileTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Test
    void documentationAndSwaggerUiAreAvailableOnlyWhenDevelopmentProfileIsActive() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Task Manager API"));
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persistAuthorization").value(false));

        assertThat(environment.getProperty("springdoc.api-docs.enabled", Boolean.class)).isTrue();
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled", Boolean.class)).isTrue();
        assertThat(environment.getProperty("springdoc.swagger-ui.persist-authorization", Boolean.class)).isFalse();
    }

    @Test
    void openApiDescribesEndpointsSecurityQueryBehaviorAndProblemDetails() throws Exception {
        MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.paths['/api/auth/register'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/tasks'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/tasks/statistics'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/tasks'].get.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks'].get.responses['401']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].put.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].put.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/tasks'].get.parameters[?(@.name=='search')].schema.maxLength")
                        .value(org.hamcrest.Matchers.contains(100)))
                .andExpect(jsonPath("$.paths['/api/tasks'].get.parameters[?(@.name=='sortBy')].schema.default")
                        .value(org.hamcrest.Matchers.contains("createdAt")))
                .andExpect(jsonPath("$.paths['/api/tasks'].get.parameters[?(@.name=='direction')].schema.default")
                        .value(org.hamcrest.Matchers.contains("desc")))
                .andExpect(jsonPath("$.paths['/api/tasks'].get.parameters[?(@.name=='page')].schema.default")
                        .value(org.hamcrest.Matchers.contains("0")))
                .andExpect(jsonPath("$.paths['/api/tasks'].get.parameters[?(@.name=='size')].schema.default")
                        .value(org.hamcrest.Matchers.contains("20")))
                .andExpect(jsonPath("$.paths['/api/tasks'].get.parameters[?(@.name=='size')].schema.maximum")
                        .value(org.hamcrest.Matchers.contains(100)))
                .andExpect(jsonPath("$.paths['/api/tasks/statistics'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/tasks/{taskId}'].put.description")
                        .value(org.hamcrest.Matchers.containsString("status, and priority are required")))
                .andExpect(jsonPath("$.components.schemas.ApiProblemDetail.properties.fieldErrors.type").value("array"))
                .andExpect(jsonPath("$.components.schemas.ApiProblemDetail.properties.fieldErrors.items.$ref")
                        .value("#/components/schemas/ApiFieldError"))
                .andExpect(jsonPath("$.components.schemas.ApiFieldError.properties.field.type").value("string"))
                .andExpect(jsonPath("$.components.schemas.ApiFieldError.properties.message.type").value("string"))
                .andExpect(jsonPath("$.components.schemas.RegisterRequest.properties.password.writeOnly").value(true))
                .andExpect(jsonPath("$.components.schemas.LoginResponse.properties.accessToken.readOnly").value(true))
                .andExpect(jsonPath("$.components.schemas.TaskRequest.required").value(
                        org.hamcrest.Matchers.containsInAnyOrder("title")))
                .andReturn();

        String spec = result.getResponse().getContentAsString();
        assertThat(spec)
                .contains("createdAt", "dueDate", "completionRate", "expiresIn")
                .doesNotContain(TestJwtSecret.BASE64, "passwordHash");
    }

    @Test
    void protectedTaskRoutesRemainUnauthorizedWithoutJwt() throws Exception {
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/tasks/statistics"))
                .andExpect(status().isUnauthorized());
    }
}
