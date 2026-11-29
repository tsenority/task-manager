package com.taskmanager.controller;

import com.taskmanager.dto.ApiProblemDetail;
import com.taskmanager.dto.LoginRequest;
import com.taskmanager.dto.LoginResponse;
import com.taskmanager.dto.RegisterRequest;
import com.taskmanager.dto.UserResponse;
import com.taskmanager.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Public account registration and login operations.")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(
            summary = "Register an account",
            description = "Public endpoint. Password is used only in the request and is never returned.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Account created.", content = @Content(
                mediaType = "application/json", schema = @Schema(implementation = UserResponse.class))),
        @ApiResponse(responseCode = "400", description = "Request validation failed.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "409", description = "Username or email is already registered.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "500", description = "Unexpected server error.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(
            summary = "Log in",
            description = "Public endpoint. Returns a JWT access token; copy it to Swagger UI's Authorize control "
                    + "to try protected task operations. The token expires after the configured lifetime "
                    + "(900 seconds by default).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Login succeeded.", content = @Content(
                mediaType = "application/json", schema = @Schema(implementation = LoginResponse.class))),
        @ApiResponse(responseCode = "400", description = "Request validation failed.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class))),
        @ApiResponse(responseCode = "401", description = "Username or password is invalid.", content = @Content(
                mediaType = "application/problem+json", schema = @Schema(implementation = ApiProblemDetail.class)))
    })
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
