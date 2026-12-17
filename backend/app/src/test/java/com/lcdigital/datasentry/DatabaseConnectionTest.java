package com.lcdigital.datasentry;

import com.lcdigital.datasentry.util.DatabaseConnection;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DatabaseMetaData;

import static org.junit.jupiter.api.Assertions.assertNotNull;

public class DatabaseConnectionTest {

    @Test
    public void testMySQLConnection() throws Exception {

        try (Connection connection = DatabaseConnection.getConnection()) {

            assertNotNull(connection);

            DatabaseMetaData metadata = connection.getMetaData();

            System.out.println();
            System.out.println("======================================");
            System.out.println("LC DATA SENTRY AI DATABASE CONNECTION");
            System.out.println("======================================");
            System.out.println("Database: " + connection.getCatalog());
            System.out.println("MySQL Version: " + metadata.getDatabaseProductVersion());
            System.out.println("Connection Status: SUCCESSFUL");
            System.out.println("======================================");
        }
    }
}