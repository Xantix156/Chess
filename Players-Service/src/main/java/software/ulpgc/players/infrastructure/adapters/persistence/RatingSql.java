package software.ulpgc.players.infrastructure.adapters.persistence;

import software.ulpgc.players.architecture.application.model.RatingAward;
import java.sql.*;
import java.util.Optional;

final class RatingSql {
    Optional<RatingAward> find(Connection connection, String id) throws SQLException {
        try (var statement = connection.prepareStatement("SELECT * FROM rating_awards WHERE match_id = ?")) {
            statement.setString(1, id);
            try (var row = statement.executeQuery()) {
                return row.next() ? Optional.of(new RatingAward(id, row.getString("winner_id"),
                        row.getString("loser_id"), row.getInt("points"))) : Optional.empty();
            }
        }
    }

    void insert(Connection connection, RatingAward award) throws SQLException {
        try (var statement = connection.prepareStatement("INSERT INTO rating_awards VALUES (?, ?, ?, ?)")) {
            statement.setString(1, award.matchId()); statement.setString(2, award.winnerId());
            statement.setString(3, award.loserId()); statement.setInt(4, award.points());
            statement.executeUpdate();
        }
    }
}
