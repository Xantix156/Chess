package software.ulpgc.matches.infrastructure.adapters.persistence;

import software.ulpgc.matches.architecture.application.domain.SearchConflictException;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.MatchmakingQueue;
import java.nio.file.Path;
import java.sql.*;
import java.time.*;
import java.util.Optional;
import java.util.function.Function;

public final class SqliteMatchmakingQueue implements MatchmakingQueue {
    private final SqliteDatabase database;
    private final MatchSearchSql searches = new MatchSearchSql();
    private final MatchSql matches = new MatchSql();

    private SqliteMatchmakingQueue(SqliteDatabase database) { this.database = database; }

    public static SqliteMatchmakingQueue open(Path path) {
        var database = new SqliteDatabase(path);
        new SqliteMatchSchema().initialize(database);
        new SqliteMatchSearchSchema().initialize(database);
        return new SqliteMatchmakingQueue(database);
    }

    @Override
    public MatchSearch search(String requestId, String playerId, Instant now, Instant expires, Function<MatchPlayers, Match> create) {
        return database.transaction(connection -> {
            searches.expire(connection, now);
            var search = join(connection, requestId, playerId, expires);
            if (search.matched()) return search;
            var opponent = searches.opponent(connection, playerId);
            if (opponent.isEmpty()) return search;
            var match = create.apply(new MatchPlayers(opponent.get().playerId(), playerId));
            matches.insert(connection, match);
            var retainedUntil = now.plus(Duration.ofDays(1));
            searches.update(connection, search.requestId(), match.id(), retainedUntil);
            searches.update(connection, opponent.get().requestId(), match.id(), retainedUntil);
            return new MatchSearch(search.requestId(), playerId, match, retainedUntil);
        });
    }

    private MatchSearch join(Connection connection, String requestId, String playerId, Instant expires) throws SQLException {
        var previous = searches.find(connection, requestId);
        if (previous.isPresent()) {
            if (!previous.get().playerId().equals(playerId)) throw new SearchConflictException();
            if (previous.get().matched()) return previous.get();
        }
        var active = searches.active(connection, playerId);
        String id = active.map(MatchSearch::requestId).orElse(requestId);
        if (active.isEmpty()) searches.insert(connection, id, playerId, expires);
        else searches.update(connection, id, null, expires);
        return new MatchSearch(id, playerId, null, expires);
    }

    @Override
    public Optional<Match> cancel(String requestId) {
        return database.transaction(connection -> {
            var search = searches.find(connection, requestId);
            if (search.isPresent() && search.get().matched()) return Optional.of(search.get().match());
            searches.remove(connection, requestId);
            return Optional.empty();
        });
    }
}
