package software.ulpgc.players.infrastructure.adapters.persistence;

import software.ulpgc.players.architecture.application.model.Player;
import software.ulpgc.players.architecture.application.model.PlayerName;
import software.ulpgc.players.architecture.application.ports.AccountPlayerRepository;
import java.time.Instant;
import java.util.Optional;

public final class SqliteAccountPlayerRepository implements AccountPlayerRepository {
    private final SqliteDatabase database;

    public SqliteAccountPlayerRepository(SqliteDatabase database) { this.database = database; }

    @Override
    public Optional<Player> findByAccountId(String accountId) {
        return database.execute(connection -> {
            String sql = "SELECT p.id, p.name, p.date, p.elo FROM accounts a JOIN players p ON p.id = a.player_id WHERE a.id = ?";
            try (var statement = connection.prepareStatement(sql)) {
                statement.setString(1, accountId);
                try (var rows = statement.executeQuery()) {
                    return rows.next() ? Optional.of(new Player(rows.getString("id"), new PlayerName(rows.getString("name")),
                            Instant.parse(rows.getString("date")), rows.getInt("elo"))) : Optional.empty();
                }
            }
        });
    }
}
