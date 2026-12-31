package software.ulpgc.players.infrastructure.adapters.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

final class SqlitePlayerSchema {
    void initialize(SqliteDatabase database) {
        String sql = definition();
        database.execute(connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute(sql);
            }
            requireColumns(connection);
            return null;
        });
    }

    private String definition() {
        try (var input = getClass().getResourceAsStream("/sql/schema.sql")) {
            if (input == null) throw new IllegalStateException("Missing players schema resource");
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read the players schema", exception);
        }
    }

    private void requireColumns(Connection connection) throws SQLException {
        Map<String, String> columns = columns(connection);
        var required = Map.of("id", "TEXT", "name", "TEXT", "date", "TEXT", "elo", "INTEGER");
        if (!columns.entrySet().containsAll(required.entrySet())) {
            throw new IllegalStateException("Incompatible players table; expected db/sqlite/schema.sql");
        }
    }

    private Map<String, String> columns(Connection connection) throws SQLException {
        Map<String, String> columns = new HashMap<>();
        try (var statement = connection.createStatement(); var rows = statement.executeQuery("PRAGMA table_info(players)")) {
            while (rows.next()) columns.put(rows.getString("name"), rows.getString("type").toUpperCase(java.util.Locale.ROOT));
        }
        return columns;
    }
}
