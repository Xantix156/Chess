package software.ulpgc.players.infrastructure.adapters.persistence;

import org.sqlite.SQLiteConfig;
import software.ulpgc.players.architecture.application.model.*;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

final class LegacyAccountsMigration {
    void migrate(SqliteDatabase destination, Path source) {
        destination.transaction(connection -> {
            copy(connection, source);
            return null;
        });
    }

    private void copy(Connection destination, Path source) throws SQLException {
        var config = new SQLiteConfig();
        config.setReadOnly(true);
        var importer = new LegacyAccountImporter();
        try (var legacy = DriverManager.getConnection("jdbc:sqlite:" + source, config.toProperties());
             var statement = legacy.prepareStatement("SELECT id, username, password_hash FROM accounts");
             var rows = statement.executeQuery()) {
            while (rows.next()) {
                var identity = new Identity(rows.getString("id"), new Username(rows.getString("username")));
                importer.copy(destination, new Account(identity, rows.getString("password_hash")));
            }
        }
    }
}
