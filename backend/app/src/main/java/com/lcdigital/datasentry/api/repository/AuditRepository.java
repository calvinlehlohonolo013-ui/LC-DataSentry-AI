package com.lcdigital.datasentry.api.repository;

import com.lcdigital.datasentry.util.DatabaseConnection;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

@Repository
public class AuditRepository {

    public void logAction(
            Long userId,
            String action,
            String entityType,
            String entityId,
            String details) {

        String sql = """
                INSERT INTO audit_logs (
                    user_id,
                    action,
                    entity_type,
                    entity_id,
                    details
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            if (userId == null) {
                statement.setNull(1, Types.BIGINT);
            } else {
                statement.setLong(1, userId);
            }

            statement.setString(2, action);
            statement.setString(3, entityType);
            statement.setString(4, entityId);

            if (details == null) {
                statement.setNull(5, Types.VARCHAR);
            } else {
                statement.setString(5, details);
            }

            statement.executeUpdate();

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not record audit activity.", e);
        }
    }
}