package software.ulpgc.matches.infrastructure.adapters.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class SqliteArchiveSchema {
    void initialize(SqliteDatabase database) {
        try (var input = getClass().getResourceAsStream("/sql/match-archive.sql")) {
            String sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            database.execute(connection -> {
                try (var statement = connection.createStatement()) { statement.execute(sql); }
                return null;
            });
        } catch (IOException exception) { throw new IllegalStateException("Cannot read the match archive schema", exception); }
    }
}
