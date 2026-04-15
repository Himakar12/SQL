package com.example.demo.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.example.demo.dto.ViewPush;

import com.example.demo.entity.SqlEntity;
import com.example.demo.entity.ViewEntity;
import com.example.demo.repo.SqlRepo;
import com.example.demo.repo.ViewRepo;

@Service
public class ViewService {

    SqlRepo sqlRepo;
    ViewRepo viewRepo;

    private static final String SQL_FOLDER = "sql-views/";

    ViewService(SqlRepo sqlRepo, ViewRepo viewRepo) {
        this.sqlRepo = sqlRepo;
        this.viewRepo = viewRepo;
    }

    // ── Extract DB name from JDBC URL ────────────────────────────────────────
    private String extractDatabaseName(String jdbcUrl) {
        String[] parts = jdbcUrl.split("/");
        String dbWithParams = parts[parts.length - 1];
        return dbWithParams.split("\\?")[0];
    }

    // ── Filesystem: Save view SQL to .sql file ───────────────────────────────
    private void saveViewToFile(String viewName, String viewSql, String status) {
        try {
            Path folderPath = Paths.get(SQL_FOLDER);
            if (!Files.exists(folderPath)) {
                Files.createDirectories(folderPath);
            }

            String content = "-- View  : " + viewName + "\n"
                           + "-- Status: " + status + "\n"
                           + "-- Synced: " + LocalDateTime.now() + "\n\n"
                           + "CREATE OR REPLACE VIEW " + viewName + " AS\n"
                           + viewSql + ";";

            Path filePath = Paths.get(SQL_FOLDER + viewName + ".sql");
            Files.writeString(filePath, content,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING);

            System.out.println("✅ SQL file saved: " + filePath.toAbsolutePath());

        } catch (IOException e) {
            System.err.println("❌ Failed to save SQL file for view '"
                    + viewName + "': " + e.getMessage());
        }
    }

    // ── Fetch all views from external DB ─────────────────────────────────────
    public List<Map<String, String>> fetchAllViews(Long sqlEntityId) {

        SqlEntity sqlEntity = sqlRepo.findById(sqlEntityId)
            .orElseThrow(() -> new RuntimeException("Connection not found"));

        String dbName = extractDatabaseName(sqlEntity.getJdbcUrl());
        System.out.println("📦 Fetching views from DB: " + dbName);

        List<Map<String, String>> viewList = new ArrayList<>();

        try (Connection conn = DriverManager.getConnection(
                sqlEntity.getJdbcUrl(),
                sqlEntity.getUsername(),
                sqlEntity.getPassword())) {

            PreparedStatement ps = conn.prepareStatement(
                "SELECT TABLE_NAME, VIEW_DEFINITION " +
                "FROM INFORMATION_SCHEMA.VIEWS " +
                "WHERE TABLE_SCHEMA = ?"
            );
            ps.setString(1, dbName);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String viewName = rs.getString("TABLE_NAME");
                String viewSql  = rs.getString("VIEW_DEFINITION");

                ViewEntity entity = viewRepo
                    .findByJdbcUrlAndUsernameAndViewName(
                        sqlEntity.getJdbcUrl(), sqlEntity.getUsername(), viewName)
                    .orElse(new ViewEntity());

                entity.setJdbcUrl(sqlEntity.getJdbcUrl());
                entity.setUsername(sqlEntity.getUsername());
                entity.setViewName(viewName);
                entity.setViewSql(viewSql);
                entity.setStatus("FETCHED");
                entity.setLastSync(LocalDateTime.now());
                viewRepo.save(entity);

                saveViewToFile(viewName, viewSql, "FETCHED");

                Map<String, String> view = new HashMap<>();
                view.put("viewName", viewName);
                view.put("viewSql", viewSql);
                view.put("filePath", SQL_FOLDER + viewName + ".sql");
                viewList.add(view);
            }

        } catch (SQLException e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            viewList.add(error);
        }

        return viewList;
    }

    // ── Create or update a view ───────────────────────────────────────────────
    public Map<String, Object> syncView(Long sqlEntityId, ViewPush request) {

        String viewName = request.getViewName();
        String viewSql  = request.getViewSql();

        SqlEntity sqlEntity = sqlRepo.findById(sqlEntityId)
            .orElseThrow(() -> new RuntimeException("Connection not found"));

        Map<String, Object> result = new HashMap<>();

        try (Connection conn = DriverManager.getConnection(
                sqlEntity.getJdbcUrl(),
                sqlEntity.getUsername(),
                sqlEntity.getPassword())) {

            DatabaseMetaData meta = conn.getMetaData();
            ResultSet views = meta.getTables(null, null, viewName, new String[]{"VIEW"});
            boolean viewExists = views.next();

            Statement stmt = conn.createStatement();
            String status;

            if (viewExists) {
                stmt.execute("CREATE OR REPLACE VIEW " + viewName + " AS " + viewSql);
                status = "UPDATED";
            } else {
                stmt.execute("CREATE VIEW " + viewName + " AS " + viewSql);
                status = "CREATED";
            }

            ViewEntity entity = viewRepo
                .findByJdbcUrlAndUsernameAndViewName(
                    sqlEntity.getJdbcUrl(), sqlEntity.getUsername(), viewName)
                .orElse(new ViewEntity());

            entity.setJdbcUrl(sqlEntity.getJdbcUrl());
            entity.setUsername(sqlEntity.getUsername());
            entity.setViewName(viewName);
            entity.setViewSql(viewSql);
            entity.setStatus(status);
            entity.setLastSync(LocalDateTime.now());
            viewRepo.save(entity);

            saveViewToFile(viewName, viewSql, status);

            result.put("status", status);
            result.put("viewName", viewName);
            result.put("viewSql", viewSql);
            result.put("filePath", SQL_FOLDER + viewName + ".sql");
            result.put("success", true);

        } catch (SQLException e) {
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ── Read local .sql file and push to DB ───────────────────────────────────
    public Map<String, Object> pushFileToDb(Long sqlEntityId, ViewPush request) {

        String viewName = request.getViewName();

        SqlEntity sqlEntity = sqlRepo.findById(sqlEntityId)
            .orElseThrow(() -> new RuntimeException("Connection not found"));

        Map<String, Object> result = new HashMap<>();

        try {
            // Step 1: Read the local .sql file
            Path filePath = Paths.get(SQL_FOLDER + viewName + ".sql");

            if (!Files.exists(filePath)) {
                result.put("success", false);
                result.put("error", "File not found: " + filePath.toAbsolutePath());
                return result;
            }

            String fileContent = Files.readString(filePath);
            System.out.println("📄 Read file: " + filePath.toAbsolutePath());

            // Step 2: Extract SQL — skip comment lines
            String extractedSql = fileContent.lines()
                .filter(line -> !line.startsWith("--") && !line.isBlank())
                .collect(Collectors.joining("\n"))
                .trim();

            // Remove trailing semicolon if present
            if (extractedSql.endsWith(";")) {
                extractedSql = extractedSql
                    .substring(0, extractedSql.length() - 1).trim();
            }

            System.out.println("📝 Extracted SQL: " + extractedSql);

            // Step 3: Run SQL on DB
            try (Connection conn = DriverManager.getConnection(
                    sqlEntity.getJdbcUrl(),
                    sqlEntity.getUsername(),
                    sqlEntity.getPassword())) {

                conn.createStatement().execute(extractedSql);

                // Step 4: Update ViewEntity
                ViewEntity entity = viewRepo
                    .findByJdbcUrlAndUsernameAndViewName(
                        sqlEntity.getJdbcUrl(), sqlEntity.getUsername(), viewName)
                    .orElse(new ViewEntity());

                entity.setJdbcUrl(sqlEntity.getJdbcUrl());
                entity.setUsername(sqlEntity.getUsername());
                entity.setViewName(viewName);
                entity.setViewSql(extractedSql);
                entity.setStatus("PUSHED_FROM_FILE");
                entity.setLastSync(LocalDateTime.now());
                viewRepo.save(entity);

                result.put("success", true);
                result.put("status", "DB updated from local file");
                result.put("viewName", viewName);
                result.put("sqlExecuted", extractedSql);
            }

        } catch (IOException e) {
            result.put("success", false);
            result.put("error", "File read error: " + e.getMessage());
        } catch (SQLException e) {
            result.put("success", false);
            result.put("error", "DB error: " + e.getMessage());
        }

        return result;
    }
}