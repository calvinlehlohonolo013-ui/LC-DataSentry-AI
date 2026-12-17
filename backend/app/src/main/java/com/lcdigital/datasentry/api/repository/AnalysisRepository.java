package com.lcdigital.datasentry.api.repository;

import com.lcdigital.datasentry.util.DatabaseConnection;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

@Repository
public class AnalysisRepository {

    public long saveAnalysis(
            long datasetId,
            long userId,
            double qualityScore,
            int missingValues,
            int invalidValues,
            int duplicateRecords,
            int duplicateCustomerIds,
            int statisticalAnomalies,
            int clusterCount,
            double silhouetteScore) {

        String sql = """
                INSERT INTO analysis_results (
                    dataset_id,
                    user_id,
                    analysis_status,
                    quality_score,
                    missing_values,
                    invalid_values,
                    duplicate_records,
                    duplicate_customer_ids,
                    statistical_anomalies,
                    cluster_count,
                    silhouette_score,
                    completed_at
                )
                VALUES (?, ?, 'COMPLETED', ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             sql,
                             PreparedStatement.RETURN_GENERATED_KEYS
                     )) {

            statement.setLong(1, datasetId);
            statement.setLong(2, userId);
            statement.setDouble(3, qualityScore);
            statement.setInt(4, missingValues);
            statement.setInt(5, invalidValues);
            statement.setInt(6, duplicateRecords);
            statement.setInt(7, duplicateCustomerIds);
            statement.setInt(8, statisticalAnomalies);

            if (clusterCount >= 0) {
                statement.setInt(9, clusterCount);
            } else {
                statement.setNull(9, Types.INTEGER);
            }

            if (Double.isFinite(silhouetteScore)) {
                statement.setDouble(10, silhouetteScore);
            } else {
                statement.setNull(10, Types.DECIMAL);
            }

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {

                if (keys.next()) {
                    return keys.getLong(1);
                }

                throw new SQLException(
                        "Analysis ID could not be generated."
                );
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not save analysis results.", e
            );
        }
    }
}