package software.ulpgc.matches.infrastructure.adapters.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class SqliteMatchSearchSchema {
    void initialize(SqliteDatabase database) {
        String sql = definition();
        database.execute(connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute(sql);
                statement.execute("CREATE UNIQUE INDEX IF NOT EXISTS waiting_player ON match_searches(player_id) WHERE match_id IS NULL");
            }
            return null;
        });
    }

    private String definition() {
        try (var input = getClass().getResourceAsStream("/sql/match-searches.sql")) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) { throw new IllegalStateException("Cannot read the matchmaking schema", exception); }
    }
}
