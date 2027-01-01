package dev.rlcraft.extreme.data.migration;

import java.sql.Connection;
import java.sql.SQLException;

/** One idempotent, forward-only schema migration step. */
public interface Migration {

    int version();

    String description();

    void apply(Connection connection) throws SQLException;
}
