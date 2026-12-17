package com.lcdigital.datasentry.api.service;

import com.lcdigital.datasentry.api.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.Locale;

@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final PasswordService passwordService;

    public RegistrationService(
            UserRepository userRepository,
            PasswordService passwordService) {

        this.userRepository = userRepository;
        this.passwordService = passwordService;
    }

    public long registerUser(
            String fullName,
            String email,
            String password) throws SQLException {

        String cleanName = fullName.trim();
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);

        if (userRepository.findByEmail(cleanEmail).isPresent()) {
            throw new IllegalArgumentException(
                    "An account with this email already exists."
            );
        }

        String passwordHash =
                passwordService.hashPassword(password);

        try {
            return userRepository.createUser(
                    cleanName,
                    cleanEmail,
                    passwordHash
            );
        } catch (SQLException e) {
            if ("23000".equals(e.getSQLState())) {
                throw new IllegalArgumentException(
                        "An account with this email already exists."
                );
            }
            throw e;
        }
    }
}