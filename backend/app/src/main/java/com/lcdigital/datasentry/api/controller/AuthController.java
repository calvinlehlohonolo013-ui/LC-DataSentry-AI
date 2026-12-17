package com.lcdigital.datasentry.api.controller;

import com.lcdigital.datasentry.api.dto.LoginRequest;
import com.lcdigital.datasentry.api.dto.RegistrationRequest;
import com.lcdigital.datasentry.api.repository.UserRepository.UserAccount;
import com.lcdigital.datasentry.api.service.JwtService;
import com.lcdigital.datasentry.api.service.LoginService;
import com.lcdigital.datasentry.api.service.RegistrationService;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.sql.SQLException;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger =
            LoggerFactory.getLogger(AuthController.class);

    private final RegistrationService registrationService;
    private final LoginService loginService;
    private final JwtService jwtService;

    public AuthController(
            RegistrationService registrationService,
            LoginService loginService,
            JwtService jwtService) {

        this.registrationService = registrationService;
        this.loginService = loginService;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @Valid @RequestBody RegistrationRequest request) {

        try {
            long userId = registrationService.registerUser(
                    request.getFullName(),
                    request.getEmail(),
                    request.getPassword()
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(
                    Map.of(
                            "message", "Account created successfully.",
                            "userId", userId,
                            "fullName", request.getFullName().trim(),
                            "email", request.getEmail().trim(),
                            "role", "ANALYST"
                    )
            );

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", e.getMessage())
            );

        } catch (SQLException e) {
            logger.error("Registration database error. SQL state: {}",
                    e.getSQLState(), e);

            return ResponseEntity.status(
                    HttpStatus.INTERNAL_SERVER_ERROR
            ).body(
                    Map.of("error", "Account could not be created.")
            );
        }
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @Valid @RequestBody LoginRequest request) {

        try {
            UserAccount account = loginService.login(
                    request.getEmail(),
                    request.getPassword()
            );

            String token = jwtService.generateToken(
                    account.getUserId(),
                    account.getEmail(),
                    account.getRole()
            );

            return ResponseEntity.ok(
                    Map.of(
                            "message", "Login successful.",
                            "token", token,
                            "userId", account.getUserId(),
                            "fullName", account.getFullName(),
                            "email", account.getEmail(),
                            "role", account.getRole()
                    )
            );

        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(
                    Map.of("error", e.getMessage())
            );

        } catch (SQLException e) {
            logger.error("Login database error. SQL state: {}",
                    e.getSQLState(), e);

            return ResponseEntity.status(
                    HttpStatus.INTERNAL_SERVER_ERROR
            ).body(
                    Map.of("error", "Login could not be completed.")
            );
        }
    }
}