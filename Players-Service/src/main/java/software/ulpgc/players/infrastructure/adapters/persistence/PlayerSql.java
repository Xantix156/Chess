package software.ulpgc.players.infrastructure.adapters.persistence;

import software.ulpgc.players.architecture.application.model.Player;
import software.ulpgc.players.architecture.application.model.PlayerName;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

final class PlayerSql {
    void insert(Connection connection, Player player) throws SQLException {
        try (var statement = connection.prepareStatement("INSERT INTO players (id, name, date, elo) VALUES (?, ?, ?, ?)")) {
            statement.setString(1, player.id());
            statement.setString(2, player.name().value());
            statement.setString(3, player.createdAt().toString());
            statement.setInt(4, player.elo());
            statement.executeUpdate();
        }
    }

    Optional<Player> findById(Connection connection, String id) throws SQLException {
        return find(connection, "id", id);
    }

    Optional<Player> findByName(Connection connection, PlayerName name) throws SQLException {
        return find(connection, "name", name.value());
    }

    void update(Connection connection, Player player) throws SQLException {
        try (var statement = connection.prepareStatement("UPDATE players SET name = ?, elo = ? WHERE id = ?")) {
            statement.setString(1, player.name().value());
            statement.setInt(2, player.elo());
            statement.setString(3, player.id());
            statement.executeUpdate();
        }
    }

    private Optional<Player> find(Connection connection, String column, String value) throws SQLException {
        String sql = "SELECT id, name, date, elo FROM players WHERE " + column + " = ?";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(player(rows)) : Optional.empty();
            }
        }
    }

    private Player player(ResultSet rows) throws SQLException {
        return new Player(rows.getString("id"), new PlayerName(rows.getString("name")),
                Instant.parse(rows.getString("date")), rows.getInt("elo"));
    }
}
