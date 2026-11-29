package com.taskmanager.service;

import com.taskmanager.dto.LoginRequest;
import com.taskmanager.dto.LoginResponse;
import com.taskmanager.dto.RegisterRequest;
import com.taskmanager.dto.UserResponse;
import com.taskmanager.entity.User;
import com.taskmanager.exception.DuplicateAccountException;
import com.taskmanager.exception.InvalidCredentialsException;
import com.taskmanager.repository.UserRepository;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final String dummyPasswordHash;

    public AuthService(
            UserRepository userRepository, PasswordEncoder passwordEncoder, JwtTokenService jwtTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public UserResponse register(RegisterRequest request) {
        String username = request.username().strip();
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsername(username)) {
            logger.warn("Registration rejected because an account already exists");
            throw new DuplicateAccountException("username");
        }
        if (userRepository.existsByEmail(email)) {
            logger.warn("Registration rejected because an account already exists");
            throw new DuplicateAccountException("email");
        }

        User user = new User(username, email, passwordEncoder.encode(request.password()));
        try {
            UserResponse response = UserResponse.from(userRepository.saveAndFlush(user));
            logger.info("Registration succeeded (userId={})", user.getId());
            return response;
        } catch (DataIntegrityViolationException exception) {
            String field = UserConstraintViolationClassifier.duplicateField(exception);
            if (field == null && userRepository.existsByUsername(username)) {
                field = "username";
            }
            if (field == null && userRepository.existsByEmail(email)) {
                field = "email";
            }
            if (field == null) {
                throw exception;
            }
            logger.warn("Registration rejected because an account already exists");
            throw new DuplicateAccountException(field);
        }
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username().strip()).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            logger.warn("Authentication failed");
            throw new InvalidCredentialsException();
        }
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            logger.warn("Authentication failed");
            throw new InvalidCredentialsException();
        }
        LoginResponse response = new LoginResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                jwtTokenService.issueToken(user),
                "Bearer",
                jwtTokenService.expiresInSeconds());
        logger.info("Authentication succeeded (userId={})", user.getId());
        return response;
    }
}
