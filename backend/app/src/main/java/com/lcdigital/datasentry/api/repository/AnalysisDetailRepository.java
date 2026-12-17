package com.lcdigital.datasentry.api.repository;

import com.lcdigital.datasentry.util.DatabaseConnection;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

@Repository
public class AnalysisDetailRepository {

    public void saveAnomaly(
            long analysisId,
            Integer sourceRowNumber,
            String columnName,
            String detectedValue,
            String anomalyType,
            String severity,
            String description) {

        String sql = """
                INSERT INTO anomalies (
                    analysis_id,
                    source_row_number,
                    column_name,
                    detected_value,
                    anomaly_type,
                    severity,
                    description
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, analysisId);

            if (sourceRowNumber == null) {
                statement.setNull(2, Types.INTEGER);
            } else {
                statement.setInt(2, sourceRowNumber);
            }

            statement.setString(3, columnName);
            statement.setString(4, detectedValue);
            statement.setString(5, anomalyType);
            statement.setString(6, severity);
            statement.setString(7, description);

            statement.executeUpdate();

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not save anomaly finding.", e);
        }
    }

    public void saveRecommendation(
            long analysisId,
            String title,
            String description,
            int affectedCount,
            String priority) {

        String sql = """
                INSERT INTO recommendations (
                    analysis_id,
                    title,
                    description,
                    affected_count,
                    priority
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, analysisId);
            statement.setString(2, title);
            statement.setString(3, description);
            statement.setInt(4, affectedCount);
            statement.setString(5, priority);

            statement.executeUpdate();

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not save recommendation.", e);
        }
    }
}