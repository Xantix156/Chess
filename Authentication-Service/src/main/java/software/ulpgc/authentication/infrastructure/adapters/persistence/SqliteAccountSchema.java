package software.ulpgc.authentication.infrastructure.adapters.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class SqliteAccountSchema {
    void initialize(SqliteDatabase database) {
        String sql = definition();
        database.execute(connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute(sql);
            }
            return null;
        });
    }

    private String definition() {
        try (var input = getClass().getResourceAsStream("/sql/accounts.sql")) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read the accounts schema", exception);
        }
    }

}
