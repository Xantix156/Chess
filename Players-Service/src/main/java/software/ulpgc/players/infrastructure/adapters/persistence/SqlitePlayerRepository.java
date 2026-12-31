package software.ulpgc.players.infrastructure.adapters.persistence;

import software.ulpgc.players.architecture.application.model.Player;
import software.ulpgc.players.architecture.application.model.PlayerName;
import software.ulpgc.players.architecture.application.ports.PlayerRepository;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.UnaryOperator;

public final class SqlitePlayerRepository implements PlayerRepository {
    private final SqliteDatabase database;
    private final PlayerSql players = new PlayerSql();

    private SqlitePlayerRepository(SqliteDatabase database) {
        this.database = database;
    }

    public static SqlitePlayerRepository open(Path path) {
        var database = new SqliteDatabase(path);
        new SqlitePlayerSchema().initialize(database);
        return new SqlitePlayerRepository(database);
    }

    @Override
    public void save(Player player) {
        database.execute(connection -> { players.insert(connection, player); return null; });
    }

    @Override
    public Optional<Player> findById(String id) {
        return database.execute(connection -> players.findById(connection, id));
    }

    @Override
    public Optional<Player> findByName(PlayerName name) {
        return database.execute(connection -> players.findByName(connection, name));
    }

    @Override
    public Optional<Player> update(String id, UnaryOperator<Player> change) {
        return database.transaction(connection -> {
            var previous = players.findById(connection, id);
            if (previous.isEmpty()) return Optional.empty();
            Player next = change.apply(previous.get());
            requireIdentity(previous.get(), next);
            players.update(connection, next);
            return Optional.of(next);
        });
    }

    private void requireIdentity(Player previous, Player next) {
        if (!previous.id().equals(next.id()) || !previous.createdAt().equals(next.createdAt())) {
            throw new IllegalArgumentException("Player identity and creation date cannot change");
        }
    }
}
