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
 * Handles database operations for dataset management.
 *
 * Every query checks the user ID to ensure that users
 * can only retrieve datasets that belong to them.
 */
@Repository
public class DatasetManagementRepository {

    /**
     * Retrieves all datasets belonging to a user.
     *
     * @param userId authenticated user's ID
     * @return list of dataset information
     */
    public List<Map<String, Object>> findAllByUser(long userId) {

        String sql = """
                SELECT dataset_id, original_filename, file_size_bytes,
                       row_count, column_count, upload_status, uploaded_at
                FROM datasets
                WHERE user_id = ?
                ORDER BY uploaded_at DESC
                """;

        List<Map<String, Object>> datasets = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            // Restrict the query to the authenticated user.
            statement.setLong(1, userId);

            try (ResultSet rs = statement.executeQuery()) {

                // Convert each database row into a response map.
                while (rs.next()) {
                    Map<String, Object> item = new LinkedHashMap<>();

                    item.put("datasetId", rs.getLong("dataset_id"));
                    item.put("filename", rs.getString("original_filename"));
                    item.put("fileSizeBytes", rs.getLong("file_size_bytes"));
                    item.put("rowCount", rs.getObject("row_count"));
                    item.put("columnCount", rs.getObject("column_count"));
                    item.put("uploadStatus", rs.getString("upload_status"));
                    item.put("uploadedAt", rs.getTimestamp("uploaded_at"));

                    datasets.add(item);
                }
            }

            return datasets;

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve datasets.", e);
        }
    }

    /**
     * Retrieves one dataset if it belongs to the specified user.
     *
     * @param datasetId dataset to retrieve
     * @param userId authenticated user's ID
     * @return dataset information, or null if not found
     */
    public Map<String, Object> findById(
            long datasetId, long userId) {

        String sql = """
                SELECT dataset_id, original_filename, file_size_bytes,
                       row_count, column_count, upload_status, uploaded_at
                FROM datasets
                WHERE dataset_id = ? AND user_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, datasetId);
            statement.setLong(2, userId);

            try (ResultSet rs = statement.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                Map<String, Object> item = new LinkedHashMap<>();

                item.put("datasetId", rs.getLong("dataset_id"));
                item.put("filename", rs.getString("original_filename"));
                item.put("fileSizeBytes", rs.getLong("file_size_bytes"));
                item.put("rowCount", rs.getObject("row_count"));
                item.put("columnCount", rs.getObject("column_count"));
                item.put("uploadStatus", rs.getString("upload_status"));
                item.put("uploadedAt", rs.getTimestamp("uploaded_at"));

                return item;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve dataset.", e);
        }
    }

    /**
     * Retrieves previous analyses for a dataset.
     *
     * The JOIN ensures that the dataset belongs to the requesting user.
     *
     * @param datasetId dataset whose history is required
     * @param userId authenticated user's ID
     * @return list of previous analyses
     */
    public List<Map<String, Object>> findAnalysisHistory(
            long datasetId, long userId) {

        String sql = """
                SELECT a.analysis_id, a.analysis_status, a.quality_score,
                       a.missing_values, a.invalid_values,
                       a.duplicate_records, a.duplicate_customer_ids,
                       a.statistical_anomalies, a.cluster_count,
                       a.silhouette_score, a.started_at, a.completed_at,
                       a.error_message
                FROM analysis_results a
                INNER JOIN datasets d ON d.dataset_id = a.dataset_id
                WHERE a.dataset_id = ? AND d.user_id = ?
                ORDER BY a.started_at DESC
                """;

        List<Map<String, Object>> history = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, datasetId);
            statement.setLong(2, userId);

            try (ResultSet rs = statement.executeQuery()) {

                while (rs.next()) {
                    Map<String, Object> item = new LinkedHashMap<>();

                    item.put("analysisId", rs.getLong("analysis_id"));
                    item.put("status", rs.getString("analysis_status"));
                    item.put("qualityScore", rs.getObject("quality_score"));
                    item.put("missingValues", rs.getObject("missing_values"));
                    item.put("invalidValues", rs.getObject("invalid_values"));
                    item.put("duplicateRecords", rs.getObject("duplicate_records"));
                    item.put("duplicateCustomerIds", rs.getObject("duplicate_customer_ids"));
                    item.put("statisticalAnomalies", rs.getObject("statistical_anomalies"));
                    item.put("clusterCount", rs.getObject("cluster_count"));
                    item.put("silhouetteScore", rs.getObject("silhouette_score"));
                    item.put("startedAt", rs.getTimestamp("started_at"));
                    item.put("completedAt", rs.getTimestamp("completed_at"));
                    item.put("errorMessage", rs.getString("error_message"));

                    history.add(item);
                }
            }

            return history;

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve analysis history.", e);
        }
    }
}