package org.somtech.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.net.URI;
import java.net.URISyntaxException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

@Configuration
public class DataSourceConfiguration {

    @Value("${spring.datasource.url}")
    private String jdbcUrl;

    @Value("${spring.datasource.username}")
    private String username;

    @Value("${spring.datasource.password}")
    private String password;

    @Bean
    public DataSource dataSource() throws SQLException, URISyntaxException {
        DatabaseInfo dbInfo = parseDatabaseUrl(jdbcUrl);
        String adminUrl = dbInfo.baseUrl() + "/postgres";

        // Create database if it doesn't exist
        try (Connection conn = DriverManager.getConnection(adminUrl, username, password)) {
            if (!databaseExists(conn, dbInfo.name())) {
                createDatabase(conn, dbInfo.name());
            }
        }

        // Build and return the actual DataSource
        return DataSourceBuilder.create()
                .url(jdbcUrl)
                .username(username)
                .password(password)
                .build();
    }

    private DatabaseInfo parseDatabaseUrl(String jdbcUrl) throws URISyntaxException {
        URI uri = new URI(jdbcUrl.substring(5)); // Remove "jdbc:"
        String host = uri.getHost();
        int port = uri.getPort() != -1 ? uri.getPort() : 5432; // Default to 5432 if missing
        String baseUrl = "jdbc:postgresql://" + host + ":" + port;
        String dbName = uri.getPath().substring(1).split("\\?")[0];
        return new DatabaseInfo(baseUrl, dbName);
    }

    private boolean databaseExists(Connection conn, String dbName) throws SQLException {
        try (ResultSet rs = conn.getMetaData().getCatalogs()) {
            while (rs.next()) {
                if (rs.getString(1).equalsIgnoreCase(dbName)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void createDatabase(Connection conn, String dbName) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE DATABASE " + dbName);
        }
    }

    private record DatabaseInfo(String baseUrl, String name) {}
    public static void validateAndInitializeDatabase(String username, String password) throws SQLException {
        try {
            String url = "jdbc:postgresql://localhost:5432/postgres";
            try (Connection conn = DriverManager.getConnection(url, username, password)) {
                // Just test if we can connect with these credentials
                return;
            }
        } catch (SQLException e) {
            throw new SQLException("Failed to validate database credentials", e);
        }
    }
}