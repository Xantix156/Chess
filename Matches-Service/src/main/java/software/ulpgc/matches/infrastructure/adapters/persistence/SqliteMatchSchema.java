package software.ulpgc.matches.infrastructure.adapters.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class SqliteMatchSchema {
    void initialize(SqliteDatabase database) {
        String sql = definition();
        database.execute(connection -> {
            try (var statement = connection.createStatement()) { statement.execute(sql); }
            return null;
        });
    }

    private String definition() {
        try (var input = getClass().getResourceAsStream("/sql/matches.sql")) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read the matches schema", exception);
        }
    }
}
