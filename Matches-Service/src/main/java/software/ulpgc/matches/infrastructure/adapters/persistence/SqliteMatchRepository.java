package software.ulpgc.matches.infrastructure.adapters.persistence;

import software.ulpgc.matches.architecture.application.model.Match;
import software.ulpgc.matches.architecture.application.ports.MatchRepository;
import java.nio.file.Path;
import java.util.Optional;

public final class SqliteMatchRepository implements MatchRepository {
    private final SqliteDatabase database;
    private final MatchSql matches = new MatchSql();

    private SqliteMatchRepository(SqliteDatabase database) { this.database = database; }

    public static SqliteMatchRepository open(Path path) {
        var database = new SqliteDatabase(path);
        new SqliteMatchSchema().initialize(database);
        return new SqliteMatchRepository(database);
    }

    @Override
    public void save(Match match) {
        database.execute(connection -> { matches.insert(connection, match); return null; });
    }

    @Override
    public Optional<Match> findById(String id) {
        return database.execute(connection -> matches.findById(connection, id));
    }
}
