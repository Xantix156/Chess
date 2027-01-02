package software.ulpgc.players.architecture.application.ports;

import software.ulpgc.players.architecture.application.model.*;
import java.util.Optional;
import java.util.function.BiFunction;

public interface RatingRepository {
    Optional<RatingAward> apply(String matchId, String winnerId, String loserId,
                                BiFunction<Player, Player, RatingUpdate> change);
}
