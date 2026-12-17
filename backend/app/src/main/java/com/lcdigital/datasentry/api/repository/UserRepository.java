package com.lcdigital.datasentry.api.repository;

import com.lcdigital.datasentry.util.DatabaseConnection;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

@Repository
public class UserRepository {

    public long createUser(
            String fullName,
            String email,
            String passwordHash) throws SQLException {

        String sql = """
                INSERT INTO users (full_name, email, password_hash, role)
                VALUES (?, ?, ?, 'ANALYST')
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     sql, PreparedStatement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, fullName);
            statement.setString(2, email);
            statement.setString(3, passwordHash);

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {

                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }

        throw new SQLException("User account could not be created.");
    }

    public Optional<UserAccount> findByEmail(String email)
            throws SQLException {

        String sql = """
                SELECT user_id, full_name, email, password_hash, role
                FROM users
                WHERE email = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    UserAccount account = new UserAccount(
                            result.getLong("user_id"),
                            result.getString("full_name"),
                            result.getString("email"),
                            result.getString("password_hash"),
                            result.getString("role")
                    );

                    return Optional.of(account);
                }
            }
        }

        return Optional.empty();
    }

    public static class UserAccount {

        private final long userId;
        private final String fullName;
        private final String email;
        private final String passwordHash;
        private final String role;

        public UserAccount(
                long userId,
                String fullName,
                String email,
                String passwordHash,
                String role) {

            this.userId = userId;
            this.fullName = fullName;
            this.email = email;
            this.passwordHash = passwordHash;
            this.role = role;
        }

        public long getUserId() {
            return userId;
        }

        public String getFullName() {
            return fullName;
        }

        public String getEmail() {
            return email;
        }

        public String getPasswordHash() {
            return passwordHash;
        }

        public String getRole() {
            return role;
        }
    }
}