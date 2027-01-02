package software.ulpgc.matches.infrastructure.adapters.persistence;

import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.MatchArchive;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

public final class SqliteMatchArchive implements MatchArchive {
    private final SqliteDatabase database;
    private final ArchiveSql sql = new ArchiveSql();

    private SqliteMatchArchive(SqliteDatabase database) { this.database = database; }

    public static SqliteMatchArchive open(Path path) {
        var database = new SqliteDatabase(path);
        new SqliteMatchSchema().initialize(database); new SqliteArchiveSchema().initialize(database);
        return new SqliteMatchArchive(database);
    }

    @Override public boolean contains(String id) {
        return database.execute(connection -> {
            try (var statement = connection.prepareStatement("SELECT 1 FROM match_archive WHERE match_id = ?")) {
                statement.setString(1, id);
                try (var rows = statement.executeQuery()) { return rows.next(); }
            }
        });
    }

    @Override public void save(ArchivedMatch match) { database.execute(connection -> { sql.insert(connection, match); return null; }); }
    @Override public List<Match> pending(LocalDate date) { return database.execute(connection -> sql.pending(connection, date)); }
    @Override public ArchivePage search(ArchiveFilter filter) { return database.transaction(connection -> sql.search(connection, filter)); }
}
