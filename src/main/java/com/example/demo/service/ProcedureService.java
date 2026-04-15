package com.example.demo.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.example.demo.dto.ProcedurePush;
import com.example.demo.entity.SqlEntity;
import com.example.demo.entity.ViewEntity;
import com.example.demo.repo.SqlRepo;
import com.example.demo.repo.ViewRepo;

@Service
public class ProcedureService {

    SqlRepo sqlRepo;
    ViewRepo viewRepo;

    private static final String SQL_FOLDER = "sql-procedures/";

    ProcedureService(SqlRepo sqlRepo, ViewRepo viewRepo) {
        this.sqlRepo = sqlRepo;
        this.viewRepo = viewRepo;
    }

    // ── Extract DB name from JDBC URL ────────────────────────────────────────
    private String extractDatabaseName(String jdbcUrl) {
        String[] parts = jdbcUrl.split("/");
        String dbWithParams = parts[parts.length - 1];
        return dbWithParams.split("\\?")[0];
    }

    // ── Filesystem: Save procedure to .sql file ──────────────────────────────
    private void saveProcedureToFile(String procedureName, String procedureSql, String status) {
        try {
            Path folderPath = Paths.get(SQL_FOLDER);
            if (!Files.exists(folderPath)) {
                Files.createDirectories(folderPath);
            }

            String content = "-- Procedure : " + procedureName + "\n"
                           + "-- Status    : " + status + "\n"
                           + "-- Synced    : " + LocalDateTime.now() + "\n\n"
                           + "DELIMITER $$\n\n"
                           + "CREATE PROCEDURE " + procedureName + "()\n"
                           + "BEGIN\n"
                           + procedureSql + "\n"
                           + "END $$\n\n"
                           + "DELIMITER ;";

            System.out.println(content);

            Path filePath = Paths.get(SQL_FOLDER + procedureName + ".sql");
            Files.writeString(filePath, content,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING);

            System.out.println("✅ Procedure file saved: " + filePath.toAbsolutePath());

        } catch (IOException e) {
            System.err.println("❌ Failed to save procedure file for '"
                    + procedureName + "': " + e.getMessage());
        }
    }

    // ── Fetch all procedures from external DB ────────────────────────────────
    public List<Map<String, String>> fetchAllProcedures(Long sqlEntityId) {

        SqlEntity sqlEntity = sqlRepo.findById(sqlEntityId)
            .orElseThrow(() -> new RuntimeException("Connection not found"));

        String dbName = extractDatabaseName(sqlEntity.getJdbcUrl());
        System.out.println("📦 Fetching procedures from DB: " + dbName);

        List<Map<String, String>> procedureList = new ArrayList<>();

        try (Connection conn = DriverManager.getConnection(
                sqlEntity.getJdbcUrl(),
                sqlEntity.getUsername(),
                sqlEntity.getPassword())) {

            PreparedStatement ps = conn.prepareStatement(
                "SELECT ROUTINE_NAME, ROUTINE_DEFINITION " +
                "FROM INFORMATION_SCHEMA.ROUTINES " +
                "WHERE ROUTINE_SCHEMA = ? " +
                "AND ROUTINE_TYPE = 'PROCEDURE'"
            );
            ps.setString(1, dbName);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String procedureName = rs.getString("ROUTINE_NAME");
                String procedureSql  = rs.getString("ROUTINE_DEFINITION");

                // Save to ViewEntity
                ViewEntity entity = viewRepo
                    .findByJdbcUrlAndUsernameAndViewName(
                        sqlEntity.getJdbcUrl(), sqlEntity.getUsername(), procedureName)
                    .orElse(new ViewEntity());

                entity.setJdbcUrl(sqlEntity.getJdbcUrl());
                entity.setUsername(sqlEntity.getUsername());
                entity.setViewName(procedureName);
                entity.setViewSql(procedureSql);
                entity.setStatus("PROCEDURE_FETCHED");
                entity.setLastSync(LocalDateTime.now());
                viewRepo.save(entity);

                // ✅ Save to .sql file
                saveProcedureToFile(procedureName, procedureSql, "FETCHED");

                Map<String, String> procedure = new HashMap<>();
                procedure.put("procedureName", procedureName);
                procedure.put("procedureSql", procedureSql);
                procedure.put("filePath", SQL_FOLDER + procedureName + ".sql");
                procedureList.add(procedure);
            }

        } catch (SQLException e) {
            Map<String, String> error = new HashMap<>();
            error.put("error", e.getMessage());
            procedureList.add(error);
        }

        return procedureList;
    }

    // ── Create or update a procedure ─────────────────────────────────────────
    public Map<String, Object> syncProcedure(Long sqlEntityId,
                                              String procedureName,
                                              String procedureSql) {

        SqlEntity sqlEntity = sqlRepo.findById(sqlEntityId)
            .orElseThrow(() -> new RuntimeException("Connection not found"));

        String dbName = extractDatabaseName(sqlEntity.getJdbcUrl());
        Map<String, Object> result = new HashMap<>();

        try (Connection conn = DriverManager.getConnection(
                sqlEntity.getJdbcUrl(),
                sqlEntity.getUsername(),
                sqlEntity.getPassword())) {

            PreparedStatement check = conn.prepareStatement(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.ROUTINES " +
                "WHERE ROUTINE_SCHEMA = ? " +
                "AND ROUTINE_TYPE = 'PROCEDURE' " +
                "AND ROUTINE_NAME = ?"
            );
            check.setString(1, dbName);
            check.setString(2, procedureName);
            ResultSet rs = check.executeQuery();
            rs.next();
            boolean exists = rs.getInt(1) > 0;

            if (exists) {
                conn.createStatement().execute("DROP PROCEDURE " + procedureName);
            }

            conn.createStatement().execute(
                "CREATE PROCEDURE " + procedureName + "() BEGIN " + procedureSql + " END"
            );

            String status = exists ? "UPDATED" : "CREATED";

            ViewEntity entity = viewRepo
                .findByJdbcUrlAndUsernameAndViewName(
                    sqlEntity.getJdbcUrl(), sqlEntity.getUsername(), procedureName)
                .orElse(new ViewEntity());

            entity.setJdbcUrl(sqlEntity.getJdbcUrl());
            entity.setUsername(sqlEntity.getUsername());
            entity.setViewName(procedureName);
            entity.setViewSql(procedureSql);
            entity.setStatus("PROCEDURE_" + status);
            entity.setLastSync(LocalDateTime.now());
            viewRepo.save(entity);

            saveProcedureToFile(procedureName, procedureSql, status);

            result.put("status", status);
            result.put("procedureName", procedureName);
            result.put("procedureSql", procedureSql);
            result.put("filePath", SQL_FOLDER + procedureName + ".sql");
            result.put("success", true);

        } catch (SQLException e) {
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    // ── Read local .sql file and push to DB ──────────────────────────────────
    public Map<String, Object> pushFileToDb(Long sqlEntityId, ProcedurePush pushEntity) {

        String procedureName = pushEntity.getProcedureName();

        SqlEntity sqlEntity = sqlRepo.findById(sqlEntityId)
            .orElseThrow(() -> new RuntimeException("Connection not found"));

        String dbName = extractDatabaseName(sqlEntity.getJdbcUrl());
        Map<String, Object> result = new HashMap<>();

        try {
            // Step 1: Read local .sql file
            Path filePath = Paths.get(SQL_FOLDER + procedureName + ".sql");

            if (!Files.exists(filePath)) {
                result.put("success", false);
                result.put("error", "File not found: " + filePath.toAbsolutePath());
                return result;
            }

            String fileContent = Files.readString(filePath);
            System.out.println("📄 Read file: " + filePath.toAbsolutePath());

            // Step 2: Skip comment lines and DELIMITER lines
            String extractedBody = fileContent.lines()
                .filter(line -> !line.startsWith("--")
                             && !line.startsWith("DELIMITER")
                             && !line.isBlank())
                .collect(Collectors.joining("\n"))
                .trim();

            System.out.println("📝 After filter:\n" + extractedBody);

            // Step 3: Remove END $$ or END$$ at the end
            if (extractedBody.endsWith("END $$")) {
                extractedBody = extractedBody
                    .substring(0, extractedBody.lastIndexOf("END $$")).trim();
            } else if (extractedBody.endsWith("END$$")) {
                extractedBody = extractedBody
                    .substring(0, extractedBody.lastIndexOf("END$$")).trim();
            }

            // Step 4: Extract body between BEGIN and end
            String procedureBody;
            if (extractedBody.contains("BEGIN")) {
                procedureBody = extractedBody
                    .substring(extractedBody.indexOf("BEGIN") + 5)
                    .trim();
            } else {
                procedureBody = extractedBody;
            }

            // Step 5: Remove trailing semicolon if present
            if (procedureBody.endsWith(";")) {
                procedureBody = procedureBody
                    .substring(0, procedureBody.length() - 1).trim();
            }

            System.out.println("📝 Extracted body: " + procedureBody);

            // Step 6: Rebuild JDBC-compatible SQL
            String finalSql = "CREATE PROCEDURE " + procedureName
                            + "() BEGIN "
                            + procedureBody
                            + "; END";

            System.out.println("📝 Final SQL: " + finalSql);

            // Step 7: Run on DB
            try (Connection conn = DriverManager.getConnection(
                    sqlEntity.getJdbcUrl(),
                    sqlEntity.getUsername(),
                    sqlEntity.getPassword())) {

                // Check if exists
                PreparedStatement check = conn.prepareStatement(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.ROUTINES " +
                    "WHERE ROUTINE_SCHEMA = ? " +
                    "AND ROUTINE_TYPE = 'PROCEDURE' " +
                    "AND ROUTINE_NAME = ?"
                );
                check.setString(1, dbName);
                check.setString(2, procedureName);
                ResultSet rs = check.executeQuery();
                rs.next();
                boolean exists = rs.getInt(1) > 0;

                // Drop first if exists
                if (exists) {
                    conn.createStatement().execute("DROP PROCEDURE " + procedureName);
                    System.out.println("🗑 Dropped existing procedure: " + procedureName);
                }

                // Create procedure
                conn.createStatement().execute(finalSql);
                System.out.println("✅ Procedure created: " + procedureName);

                // Step 8: Update ViewEntity
                ViewEntity entity = viewRepo
                    .findByJdbcUrlAndUsernameAndViewName(
                        sqlEntity.getJdbcUrl(), sqlEntity.getUsername(), procedureName)
                    .orElse(new ViewEntity());

                entity.setJdbcUrl(sqlEntity.getJdbcUrl());
                entity.setUsername(sqlEntity.getUsername());
                entity.setViewName(procedureName);
                entity.setViewSql(finalSql);
                entity.setStatus("PROCEDURE_PUSHED_FROM_FILE");
                entity.setLastSync(LocalDateTime.now());
                viewRepo.save(entity);

                result.put("success", true);
                result.put("status", exists ? "UPDATED" : "CREATED");
                result.put("procedureName", procedureName);
                result.put("sqlExecuted", finalSql);
                result.put("filePath", SQL_FOLDER + procedureName + ".sql");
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