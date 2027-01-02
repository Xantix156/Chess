package software.ulpgc.matches.infrastructure.adapters.persistence;

import software.ulpgc.matches.architecture.application.model.*;
import java.sql.*;
import java.time.Instant;

final class ArchiveRows {
    Match match(ResultSet row) throws SQLException {
        return new Match(row.getString("id"), row.getString("game_id"),
                new MatchPlayers(row.getString("white_player_id"), row.getString("black_player_id")), Instant.parse(row.getString("created_at")));
    }

    ArchivedMatch entry(ResultSet row) throws SQLException {
        var match = match(row);
        var players = new MatchParticipants(new PlayerProfile(match.players().whitePlayerId(), row.getString("white_name"), row.getInt("white_elo")),
                new PlayerProfile(match.players().blackPlayerId(), row.getString("black_name"), row.getInt("black_elo")));
        return new ArchivedMatch(match, players, MatchOutcome.valueOf(row.getString("outcome")));
    }
}
