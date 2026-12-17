package com.lcdigital.datasentry.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String URL =
            System.getenv("DATASENTRY_DB_URL");

    private static final String USER =
            System.getenv("DATASENTRY_DB_USER");

    private static final String PASSWORD =
            System.getenv("DATASENTRY_DB_PASSWORD");

    public static Connection getConnection() throws SQLException {

        if (URL == null || USER == null || PASSWORD == null
                || URL.isBlank() || USER.isBlank() || PASSWORD.isBlank()) {
            throw new SQLException(
                    "Database configuration is missing. Check environment variables."
            );
        }

        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}