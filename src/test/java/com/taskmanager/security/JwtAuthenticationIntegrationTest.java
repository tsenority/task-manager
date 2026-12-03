package com.taskmanager.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.taskmanager.TestJwtSecret;
import com.taskmanager.entity.User;
import com.taskmanager.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "security.jwt.secret=" + TestJwtSecret.BASE64)
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Transactional
class JwtAuthenticationIntegrationTest {

    private static final String PASSWORD = "correct horse battery";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void createUsers() {
        userRepository.saveAndFlush(
                new User("alice", "alice@example.com", passwordEncoder.encode(PASSWORD)));
        userRepository.saveAndFlush(
                new User("bob", "bob@example.com", passwordEncoder.encode(PASSWORD)));
    }

    @Test
    void registrationAndLoginArePublicAndLoginReturnsSignedJwt() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .header(HttpHeaders.ORIGIN, "http://localhost:8081")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"carol","email":"carol@example.com","password":"correct horse battery"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:8081"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"carol","password":"correct horse battery"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("carol"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        String token = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        mockMvc.perform(get("/api/tasks").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());

        assertThat(login.getResponse().getContentAsString()).doesNotContain(PASSWORD);
    }

    @Test
    void builtInIssuerValidatorAcceptsIssuerAfterJwtClaimConversion() throws Exception {
        String token = login("alice");
        Jwt decoded = jwtDecoder.decode(token);

        assertThat(decoded.getClaim("iss").toString()).isEqualTo("task-manager");
        mockMvc.perform(get("/api/tasks").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void missingMalformedExpiredAndTamperedTokensReturnProblemDetail401() throws Exception {
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());

        expectUnauthorized("not-a-jwt");
        expectUnauthorized(signedToken("1", "task-manager", "task-manager-api", Instant.now().minusSeconds(2)));

        String validToken = login("alice");
        String[] algorithmParts = validToken.split("\\.");
        algorithmParts[0] = java.util.Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString("{\"alg\":\"HS384\",\"typ\":\"JWT\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        expectUnauthorized(String.join(".", algorithmParts));

        String[] parts = validToken.split("\\.");
        parts[2] = (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        expectUnauthorized(String.join(".", parts));
    }

    @Test
    void requiredClaimsAndPositiveNumericSubjectAreValidated() throws Exception {
        Instant future = Instant.now().plusSeconds(120);
        for (String invalidSubject : new String[] {null, "", "0", "-1", "alice", "9223372036854775808"}) {
            expectUnauthorized(signedToken(invalidSubject, "task-manager", "task-manager-api", future));
        }
        expectUnauthorized(signedToken("1", null, "task-manager-api", future));
        expectUnauthorized(signedToken("1", "task-manager", null, future));
        expectUnauthorized(signedToken("1", "wrong-issuer", "task-manager-api", future));
        expectUnauthorized(signedToken("1", "task-manager", "wrong-audience", future));
        expectUnauthorized(signedTokenWithoutExpiry());
    }

    @Test
    void authenticatedUsersCanCrudOnlyTheirOwnTasks() throws Exception {
        String aliceToken = login("alice");
        String bobToken = login("bob");

        MvcResult created = mockMvc.perform(withBearer(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Alice task","id":999,"user":{"id":2}}
                                """), aliceToken))
                .andExpect(status().isCreated())
                .andReturn();
        Number taskIdValue = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        long taskId = taskIdValue.longValue();

        mockMvc.perform(withBearer(get("/api/tasks"), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(taskId))
                .andExpect(jsonPath("$.content[0].title").value("Alice task"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));
        mockMvc.perform(withBearer(get("/api/tasks"), bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(withBearer(get("/api/tasks/" + taskId), bobToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(withBearer(put("/api/tasks/" + taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Changed by Bob","status":"COMPLETED","priority":"HIGH"}
                                """), bobToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(withBearer(delete("/api/tasks/" + taskId), bobToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(withBearer(put("/api/tasks/" + taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Alice updated","status":"IN_PROGRESS","priority":"HIGH"}
                                """), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Alice updated"));
        mockMvc.perform(withBearer(get("/api/tasks/" + taskId), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Alice updated"));
        mockMvc.perform(withBearer(delete("/api/tasks/" + taskId), aliceToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(withBearer(get("/api/tasks/" + taskId), aliceToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void oldUserIdTaskRoutesAreNoLongerMapped() throws Exception {
        mockMvc.perform(withBearer(get("/api/users/1/tasks"), login("alice")))
                .andExpect(status().isNotFound());
    }

    @Test
    void taskStatisticsRequireAuthenticationAndAreScopedToTheJwtPrincipal() throws Exception {
        mockMvc.perform(get("/api/tasks/statistics"))
                .andExpect(status().isUnauthorized());

        String aliceToken = login("alice");
        String bobToken = login("bob");
        createTask(aliceToken, "Alice pending", "", "TODO", "HIGH");
        createTask(aliceToken, "Alice in progress", "", "IN_PROGRESS", "LOW");
        createTask(aliceToken, "Alice completed", "", "COMPLETED", "HIGH");
        createTask(bobToken, "Bob task", "", "TODO", "HIGH");

        mockMvc.perform(withBearer(get("/api/tasks/statistics"), aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.completedTasks").value(1))
                .andExpect(jsonPath("$.pendingTasks").value(1))
                .andExpect(jsonPath("$.inProgressTasks").value(1))
                .andExpect(jsonPath("$.overdueTasks").value(0))
                .andExpect(jsonPath("$.highPriorityTasks").value(2))
                .andExpect(jsonPath("$.completionRate").value(33.33));

        mockMvc.perform(withBearer(get("/api/tasks/statistics"), bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(1))
                .andExpect(jsonPath("$.completedTasks").value(0))
                .andExpect(jsonPath("$.pendingTasks").value(1))
                .andExpect(jsonPath("$.inProgressTasks").value(0))
                .andExpect(jsonPath("$.overdueTasks").value(0))
                .andExpect(jsonPath("$.highPriorityTasks").value(1))
                .andExpect(jsonPath("$.completionRate").value(0.00));
    }

    @Test
    void corsPreflightAllowsReactOriginAndBearerHeaders() throws Exception {
        mockMvc.perform(options("/api/tasks")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                        org.hamcrest.Matchers.containsString("POST")))
                .andExpect(header().exists(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS));
    }

    @Test
    void corsRejectsOriginsNotInTheExactAllowList() throws Exception {
        mockMvc.perform(options("/api/auth/register")
                        .header(HttpHeaders.ORIGIN, "https://untrusted.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void combinedSearchFiltersSortingAndPaginationRemainScopedToPrincipal() throws Exception {
        String aliceToken = login("alice");
        String bobToken = login("bob");
        createTask(aliceToken, "Launch Checklist", "Confirm readiness", "IN_PROGRESS", "HIGH");
        createTask(aliceToken, "Launch Follow-up", "Review dependencies", "IN_PROGRESS", "HIGH");
        createTask(aliceToken, "Launch archived", "Old checklist", "COMPLETED", "HIGH");
        createTask(bobToken, "Launch foreign", "Confirm readiness", "IN_PROGRESS", "HIGH");

        mockMvc.perform(withBearer(get(
                        "/api/tasks?search=LAUNCH&status=in_progress&priority=high&sortBy=title&direction=asc&page=1&size=1"),
                        aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Launch Follow-up"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void emptySearchIsIgnoredAndInvalidQueryParametersReturnProblemDetail400() throws Exception {
        String token = login("alice");
        createTask(token, "Task", "Description", "TODO", "MEDIUM");

        mockMvc.perform(withBearer(get("/api/tasks").param("search", "   "), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        for (String invalidQuery : new String[] {
            "search=" + "x".repeat(101),
            "page=-1",
            "page=21474837&size=100",
            "page=not-a-number",
            "size=0",
            "size=101",
            "status=NOT_A_STATUS",
            "priority=URGENT",
            "sortBy=password",
            "direction=sideways"
        }) {
            mockMvc.perform(withBearer(get("/api/tasks?" + invalidQuery), token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.detail").value("Invalid task query parameters."))
                    .andExpect(jsonPath("$.fieldErrors").isArray())
                    .andExpect(jsonPath("$.fieldErrors").isNotEmpty());
        }
    }

    private String login(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private void createTask(
            String token, String title, String description, String status, String priority) throws Exception {
        mockMvc.perform(withBearer(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"%s","description":"%s","status":"%s","priority":"%s"}
                                """.formatted(title, description, status, priority)), token))
                .andExpect(status().isCreated());
    }

    private void expectUnauthorized(String token) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/tasks").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        HttpHeaders.WWW_AUTHENTICATE,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("Bearer"),
                                org.hamcrest.Matchers.containsString("error=\"invalid_token\""),
                                org.hamcrest.Matchers.containsString(
                                        "error_description=\"The access token is invalid or expired\""))))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andReturn();
        assertThat(result.getResponse().getContentAsString())
                .doesNotContain(token)
                .doesNotContain(PASSWORD)
                .doesNotContain(TestJwtSecret.BASE64);
        assertThat(result.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE))
                .doesNotContain("signature")
                .doesNotContain("issuer")
                .doesNotContain("audience")
                .doesNotContain("Subject claim")
                .doesNotContain("Expiration claim");
    }

    private String signedToken(String subject, String issuer, String audience, Instant expiresAt) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder().issuedAt(now.minusSeconds(10));
        if (issuer != null) {
            claims.issuer(issuer);
        }
        if (audience != null) {
            claims.audience(List.of(audience));
        }
        if (subject != null) {
            claims.subject(subject);
        }
        if (expiresAt != null) {
            claims.expiresAt(expiresAt);
        }
        return jwtEncoder.encode(JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
    }

    private String signedTokenWithoutExpiry() {
        return signedToken("1", "task-manager", "task-manager-api", null);
    }

    private MockHttpServletRequestBuilder withBearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }
}
