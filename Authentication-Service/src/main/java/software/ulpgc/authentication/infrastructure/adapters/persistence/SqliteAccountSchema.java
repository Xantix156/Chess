package software.ulpgc.authentication.infrastructure.adapters.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class SqliteAccountSchema {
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
        try (var input = getClass().getResourceAsStream("/sql/accounts.sql")) {
            if (input == null) throw new IllegalStateException("Missing accounts schema resource");
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read the accounts schema", exception);
        }
    }

    private void requireColumns(Connection connection) throws SQLException {
        var required = Map.of("id", "TEXT", "username", "TEXT", "password_hash", "TEXT");
        if (!columns(connection).entrySet().containsAll(required.entrySet())) {
            throw new IllegalStateException("Incompatible accounts table; expected sql/accounts.sql");
        }
    }

    private Map<String, String> columns(Connection connection) throws SQLException {
        Map<String, String> columns = new HashMap<>();
        try (var statement = connection.createStatement(); var rows = statement.executeQuery("PRAGMA table_info(accounts)")) {
            while (rows.next()) columns.put(rows.getString("name"), rows.getString("type").toUpperCase(Locale.ROOT));
        }
        return columns;
    }
}
