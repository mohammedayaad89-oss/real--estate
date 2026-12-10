package com.realestate.util;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

/**
 * Plain JDBC connection provider configured from application properties / environment variables.
 * Also initializes schema.sql and seed.sql automatically when the H2 demo profile is enabled.
 */
@Component
public class DBConnection {

    private final String url;
    private final String username;
    private final String password;
    private final String driverClassName;
    private final boolean initDemo;

    public DBConnection(
            @Value("${app.db.url}") String url,
            @Value("${app.db.username}") String username,
            @Value("${app.db.password:}") String password,
            @Value("${app.db.driver:com.mysql.cj.jdbc.Driver}") String driverClassName,
            @Value("${app.db.init-demo:false}") boolean initDemo) {
        this.url = url;
        this.username = username;
        this.password = password == null ? "" : password;
        this.driverClassName = driverClassName;
        this.initDemo = initDemo;
        loadDriver();
    }

    private void loadDriver() {
        try {
            Class.forName(driverClassName);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("JDBC Driver not found: " + driverClassName, e);
        }
    }

    @PostConstruct
    public void initDemoDatabaseIfEnabled() {
        if (!initDemo) {
            return;
        }
        try (Connection conn = getConnection()) {
            boolean hasAdminTable = false;
            try (ResultSet rs = conn.getMetaData().getTables(null, null, "ADMIN", null)) {
                if (rs.next()) {
                    hasAdminTable = true;
                }
            }
            if (!hasAdminTable) {
                try (ResultSet rs = conn.getMetaData().getTables(null, null, "admin", null)) {
                    if (rs.next()) {
                        hasAdminTable = true;
                    }
                }
            }
            if (!hasAdminTable) {
                executeSqlScript(conn, "schema.sql");
                executeSqlScript(conn, "seed.sql");
            }
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Failed to initialize demo database", e);
        }
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    public static void executeSqlScript(Connection conn, String classpathResource) throws IOException, SQLException {
        ClassPathResource resource = new ClassPathResource(classpathResource);
        String sqlText;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            sqlText = reader.lines()
                    .filter(line -> !line.trim().startsWith("--"))
                    .collect(Collectors.joining("\n"));
        }

        String[] statements = sqlText.split(";");
        try (Statement stmt = conn.createStatement()) {
            for (String raw : statements) {
                String sql = raw.trim();
                if (!sql.isEmpty()) {
                    stmt.execute(sql);
                }
            }
        }
    }
}
