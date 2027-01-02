package software.ulpgc.players.infrastructure.adapters.persistence;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;

final class DatabaseBackup {
    static void create(Path database) {
        Path backup = database.resolveSibling(database.getFileName() + ".before-merge");
        if (!Files.exists(database) || Files.exists(backup)) return;
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.prepareStatement("VACUUM INTO ?")) {
            statement.setString(1, backup.toAbsolutePath().toString());
            statement.execute();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not back up database before merging", exception);
        }
    }
}
