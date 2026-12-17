package com.lcdigital.datasentry.api.repository;

import com.lcdigital.datasentry.util.DatabaseConnection;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

@Repository
public class DatasetAccessRepository {

    public boolean belongsToUser(
            String storedFilename,
            long userId) {

        String sql = """
                SELECT COUNT(*)
                FROM datasets
                WHERE stored_filename = ?
                AND user_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, storedFilename);
            statement.setLong(2, userId);

            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getInt(1) > 0;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not verify dataset ownership.", e
            );
        }
    }

    public long findDatasetId(
            String storedFilename,
            long userId) {

        String sql = """
                SELECT dataset_id
                FROM datasets
                WHERE stored_filename = ?
                AND user_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, storedFilename);
            statement.setLong(2, userId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return result.getLong("dataset_id");
                }

                throw new IllegalArgumentException(
                        "Dataset was not found for this user."
                );
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve dataset ID.", e
            );
        }
    }
}