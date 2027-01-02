package software.ulpgc.players.infrastructure.adapters.persistence;

import java.nio.file.Files;
import java.nio.file.Path;

public final class PlayersDatabase {
    private PlayersDatabase() {}

    public static SqliteDatabase open(Path path, Path legacy) {
        boolean merge = legacy != null && Files.exists(legacy)
                && !path.toAbsolutePath().normalize().equals(legacy.toAbsolutePath().normalize());
        if (merge) {
            DatabaseBackup.create(path);
            DatabaseBackup.create(legacy);
        }
        var database = SqliteDatabase.open(path);
        if (merge) new LegacyAccountsMigration().migrate(database, legacy);
        return database;
    }
}
