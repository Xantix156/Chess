package software.ulpgc.matches.infrastructure.adapters.persistence;

import software.ulpgc.matches.architecture.application.model.MatchSearch;
import java.sql.*;
import java.time.Instant;
import java.util.Optional;

final class MatchSearchSql {
    private final MatchSql matches = new MatchSql();

    Optional<MatchSearch> find(Connection connection, String requestId) throws SQLException {
        return query(connection, "SELECT * FROM match_searches WHERE request_id = ?", requestId);
    }

    Optional<MatchSearch> active(Connection connection, String playerId) throws SQLException {
        return query(connection, "SELECT * FROM match_searches WHERE player_id = ? AND match_id IS NULL", playerId);
    }

    Optional<MatchSearch> opponent(Connection connection, String playerId) throws SQLException {
        return query(connection, "SELECT * FROM match_searches WHERE player_id <> ? AND match_id IS NULL ORDER BY rowid LIMIT 1", playerId);
    }

    private Optional<MatchSearch> query(Connection connection, String sql, String value) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                String matchId = rows.getString("match_id");
                var match = matchId == null ? null : matches.findById(connection, matchId).orElseThrow();
                return Optional.of(new MatchSearch(rows.getString("request_id"), rows.getString("player_id"), match,
                        Instant.ofEpochMilli(rows.getLong("expires_at"))));
            }
        }
    }

    void insert(Connection connection, String requestId, String playerId, Instant expires) throws SQLException {
        try (var statement = connection.prepareStatement("INSERT INTO match_searches (request_id, player_id, expires_at) VALUES (?, ?, ?)")) {
            statement.setString(1, requestId); statement.setString(2, playerId); statement.setLong(3, expires.toEpochMilli()); statement.executeUpdate();
        }
    }

    void update(Connection connection, String requestId, String matchId, Instant expires) throws SQLException {
        try (var statement = connection.prepareStatement("UPDATE match_searches SET match_id = ?, expires_at = ? WHERE request_id = ?")) {
            statement.setString(1, matchId); statement.setLong(2, expires.toEpochMilli()); statement.setString(3, requestId); statement.executeUpdate();
        }
    }

    void remove(Connection connection, String requestId) throws SQLException {
        try (var statement = connection.prepareStatement("DELETE FROM match_searches WHERE request_id = ?")) {
            statement.setString(1, requestId); statement.executeUpdate();
        }
    }

    void expire(Connection connection, Instant now) throws SQLException {
        try (var statement = connection.prepareStatement("DELETE FROM match_searches WHERE expires_at <= ?")) {
            statement.setLong(1, now.toEpochMilli()); statement.executeUpdate();
        }
    }
}
