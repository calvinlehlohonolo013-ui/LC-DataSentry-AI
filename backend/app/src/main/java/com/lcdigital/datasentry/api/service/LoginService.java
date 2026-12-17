package com.lcdigital.datasentry.api.service;

import com.lcdigital.datasentry.api.repository.UserRepository;
import com.lcdigital.datasentry.api.repository.UserRepository.UserAccount;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;

@Service
public class LoginService {

    private final UserRepository userRepository;
    private final PasswordService passwordService;

    public LoginService(
            UserRepository userRepository,
            PasswordService passwordService) {

        this.userRepository = userRepository;
        this.passwordService = passwordService;
    }

    public UserAccount login(String email, String password)
            throws SQLException {

        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);

        Optional<UserAccount> account =
                userRepository.findByEmail(cleanEmail);

        if (account.isEmpty()
                || !passwordService.verifyPassword(
                        password,
                        account.get().getPasswordHash())) {

            throw new IllegalArgumentException(
                    "Invalid email address or password."
            );
        }

        return account.get();
    }
}