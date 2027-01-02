package software.ulpgc.players.infrastructure.adapters.persistence;

import software.ulpgc.players.architecture.application.domain.RatingConflictException;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.ports.RatingRepository;
import java.util.Optional;
import java.util.function.BiFunction;

public final class SqliteRatingRepository implements RatingRepository {
    private final SqliteDatabase database;
    private final PlayerSql players = new PlayerSql();
    private final RatingSql ratings = new RatingSql();

    public SqliteRatingRepository(SqliteDatabase database) {
        this.database = database;
        new SqliteRatingSchema().initialize(database);
    }

    @Override
    public Optional<RatingAward> apply(String id, String winnerId, String loserId, BiFunction<Player, Player, RatingUpdate> change) {
        return database.transaction(connection -> {
            var previous = ratings.find(connection, id);
            if (previous.isPresent()) return previous(previous.get(), winnerId, loserId);
            var winner = players.findById(connection, winnerId);
            var loser = players.findById(connection, loserId);
            if (winner.isEmpty() || loser.isEmpty()) return Optional.empty();
            var update = change.apply(winner.get(), loser.get());
            players.update(connection, update.winner()); players.update(connection, update.loser());
            var award = new RatingAward(id, winnerId, loserId, update.points());
            ratings.insert(connection, award);
            return Optional.of(award);
        });
    }

    private Optional<RatingAward> previous(RatingAward award, String winnerId, String loserId) {
        if (!award.winnerId().equals(winnerId) || !award.loserId().equals(loserId)) throw new RatingConflictException();
        return Optional.of(award);
    }
}
