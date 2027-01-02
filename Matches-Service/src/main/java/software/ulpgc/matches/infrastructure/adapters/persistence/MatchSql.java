package software.ulpgc.matches.infrastructure.adapters.persistence;

import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;
import software.ulpgc.matches.architecture.application.domain.DuplicateMatchGameException;
import software.ulpgc.matches.architecture.application.model.Match;
import software.ulpgc.matches.architecture.application.model.MatchPlayers;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

final class MatchSql {
    void insert(Connection connection, Match match) throws SQLException {
        String sql = "INSERT INTO matches (id, game_id, white_player_id, black_player_id, created_at) VALUES (?, ?, ?, ?, ?)";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, match.id());
            statement.setString(2, match.gameId());
            statement.setString(3, match.players().whitePlayerId());
            statement.setString(4, match.players().blackPlayerId());
            statement.setString(5, match.createdAt().toString());
            statement.executeUpdate();
        } catch (SQLiteException exception) {
            if (exception.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE) throw new DuplicateMatchGameException();
            throw exception;
        }
    }

    Optional<Match> findById(Connection connection, String id) throws SQLException {
        String sql = "SELECT id, game_id, white_player_id, black_player_id, created_at FROM matches WHERE id = ?";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                var players = new MatchPlayers(rows.getString("white_player_id"), rows.getString("black_player_id"));
                return Optional.of(new Match(rows.getString("id"), rows.getString("game_id"), players,
                        Instant.parse(rows.getString("created_at"))));
            }
        }
    }
}
