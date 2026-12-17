package com.lcdigital.datasentry.api.repository;

import com.lcdigital.datasentry.util.DatabaseConnection;

import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

@Repository
public class DatasetRepository {

    public long saveDataset(
            long userId,
            String originalFilename,
            String storedFilename,
            String storagePath,
            long fileSizeBytes) {

        String sql = """
                INSERT INTO datasets (
                    user_id,
                    original_filename,
                    stored_filename,
                    storage_path,
                    file_size_bytes,
                    upload_status
                )
                VALUES (?, ?, ?, ?, ?, 'UPLOADED')
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement(
                             sql,
                             PreparedStatement.RETURN_GENERATED_KEYS
                     )) {

            statement.setLong(1, userId);
            statement.setString(2, originalFilename);
            statement.setString(3, storedFilename);
            statement.setString(4, storagePath);
            statement.setLong(5, fileSizeBytes);

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {

                if (keys.next()) {
                    return keys.getLong(1);
                }

                throw new SQLException(
                        "Dataset ID could not be generated."
                );
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not save dataset information.",
                    e
            );
        }
    }
}