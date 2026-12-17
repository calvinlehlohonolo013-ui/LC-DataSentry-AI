package com.lcdigital.datasentry.api.repository;

import com.lcdigital.datasentry.util.DatabaseConnection;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Database repository for the LC DataSentry AI audit dashboard.
 *
 * This repository reads audit records without modifying the
 * existing audit logging functionality.
 */
@Repository
public class AuditDashboardRepository {

    /**
     * Returns overall audit statistics.
     *
     * When admin is true, statistics cover the entire platform.
     * Otherwise, statistics cover only the specified user.
     */
    public Map<String, Object> getStatistics(
            long userId, boolean admin) {

        String sql = """
                SELECT
                    COUNT(*) AS totalEvents,
                    COUNT(DISTINCT action) AS actionTypes,
                    COALESCE(
                        SUM(
                            CASE
                                WHEN DATE(created_at) = CURRENT_DATE
                                THEN 1
                                ELSE 0
                            END
                        ), 0
                    ) AS eventsToday
                FROM audit_logs
                """ + (admin ? "" : " WHERE user_id = ?");

        Map<String, Object> statistics = new LinkedHashMap<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            // Restrict non-admin users to their own audit records.
            if (!admin) {
                statement.setLong(1, userId);
            }

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    statistics.put(
                            "totalEvents",
                            result.getLong("totalEvents"));

                    statistics.put(
                            "actionTypes",
                            result.getLong("actionTypes"));

                    statistics.put(
                            "eventsToday",
                            result.getLong("eventsToday"));
                }
            }

            return statistics;

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve audit statistics.", e);
        }
    }

    /**
     * Returns the most frequently recorded audit actions.
     */
    public List<Map<String, Object>> getActionSummary(
            long userId, boolean admin) {

        String sql = """
                SELECT action, COUNT(*) AS total
                FROM audit_logs
                """ + (admin ? "" : " WHERE user_id = ?")
                + """
                GROUP BY action
                ORDER BY total DESC
                LIMIT 10
                """;

        List<Map<String, Object>> actions = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            if (!admin) {
                statement.setLong(1, userId);
            }

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {
                    Map<String, Object> action = new LinkedHashMap<>();

                    action.put("action", result.getString("action"));
                    action.put("total", result.getLong("total"));

                    actions.add(action);
                }
            }

            return actions;

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve audit action summary.", e);
        }
    }

    /**
     * Retrieves recent audit events.
     *
     * The limit is restricted to prevent excessively large responses.
     */
    public List<Map<String, Object>> getRecentEvents(
            long userId, boolean admin, int requestedLimit) {

        int limit = Math.max(1, Math.min(requestedLimit, 100));

        String sql = """
                SELECT
                    audit_id,
                    user_id,
                    action,
                    entity_type,
                    entity_id,
                    details,
                    ip_address,
                    created_at
                FROM audit_logs
                """ + (admin ? "" : " WHERE user_id = ?")
                + """
                ORDER BY created_at DESC
                LIMIT ?
                """;

        List<Map<String, Object>> events = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            int parameter = 1;

            if (!admin) {
                statement.setLong(parameter++, userId);
            }

            statement.setInt(parameter, limit);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {
                    Map<String, Object> event = new LinkedHashMap<>();

                    event.put("auditId", result.getLong("audit_id"));

                    long recordedUserId = result.getLong("user_id");

                    event.put(
                            "userId",
                            result.wasNull() ? null : recordedUserId);

                    event.put("action", result.getString("action"));
                    event.put("entityType", result.getString("entity_type"));
                    event.put("entityId", result.getString("entity_id"));
                    event.put("details", result.getString("details"));
                    event.put("ipAddress", result.getString("ip_address"));
                    event.put("createdAt", result.getTimestamp("created_at"));

                    events.add(event);
                }
            }

            return events;

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve recent audit events.", e);
        }
    }
}