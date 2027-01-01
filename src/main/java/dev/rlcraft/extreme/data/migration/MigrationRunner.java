package dev.rlcraft.extreme.data.migration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

/**
 * Runs numbered SQLite migrations inside transactions, records applied versions in
 * {@code rlc_schema_version}, backs up the database file before migrating an existing DB,
 * and refuses to run against a database created by a newer plugin version (downgrade guard).
 */
public final class MigrationRunner {

    private final List<Migration> migrations;
    private final Logger logger;

    public MigrationRunner(List<Migration> migrations, Logger logger) {
        this.migrations = migrations.stream()
                .sorted(Comparator.comparingInt(Migration::version))
                .toList();
        this.logger = logger;
    }

    public int latestVersion() {
        return migrations.isEmpty() ? 0 : migrations.getLast().version();
    }

    public int run(Connection connection, Path dbFile) throws SQLException, IOException {
        ensureVersionTable(connection);
        int current = currentVersion(connection);
        int target = latestVersion();

        if (current > target) {
            throw new IllegalStateException(
                    "Database có schema phiên bản " + current + ", mới hơn bản plugin hiện tại hỗ trợ (" + target
                            + "). Từ chối ghi để tránh làm hỏng dữ liệu. Hãy cập nhật plugin hoặc khôi phục bản sao lưu.");
        }
        if (current == target) {
            return current;
        }

        if (current > 0 && dbFile != null && Files.exists(dbFile)) {
            Path backup = dbFile.resolveSibling(dbFile.getFileName() + ".bak-v" + current);
            Files.copy(dbFile, backup, StandardCopyOption.REPLACE_EXISTING);
            logger.info("[DB] Đã sao lưu database trước khi migration: " + backup.getFileName());
        }

        boolean prevAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            for (Migration migration : migrations) {
                if (migration.version() <= current) {
                    continue;
                }
                logger.info("[DB] Đang chạy migration v" + migration.version() + ": " + migration.description());
                migration.apply(connection);
                try (PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO rlc_schema_version(version, description, applied_at) VALUES (?, ?, ?)")) {
                    ps.setInt(1, migration.version());
                    ps.setString(2, migration.description());
                    ps.setLong(3, System.currentTimeMillis());
                    ps.executeUpdate();
                }
                connection.commit();
                current = migration.version();
            }
            return current;
        } catch (SQLException | RuntimeException e) {
            try {
                connection.rollback();
            } catch (SQLException ignored) {
            }
            throw e;
        } finally {
            connection.setAutoCommit(prevAutoCommit);
        }
    }

    private void ensureVersionTable(Connection connection) throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS rlc_schema_version (
                        version INTEGER PRIMARY KEY,
                        description TEXT NOT NULL,
                        applied_at INTEGER NOT NULL
                    )
                    """);
        }
    }

    private int currentVersion(Connection connection) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version), 0) FROM rlc_schema_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
