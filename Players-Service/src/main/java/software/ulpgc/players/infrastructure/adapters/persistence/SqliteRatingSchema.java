package software.ulpgc.players.infrastructure.adapters.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class SqliteRatingSchema {
    void initialize(SqliteDatabase database) {
        try (var input = getClass().getResourceAsStream("/sql/rating-awards.sql")) {
            String sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            database.execute(connection -> {
                try (var statement = connection.createStatement()) { statement.execute(sql); }
                return null;
            });
        } catch (IOException exception) { throw new IllegalStateException("Cannot read the ratings schema", exception); }
    }
}
