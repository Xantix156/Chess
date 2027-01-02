package software.ulpgc.matches.architecture.application.ports;

import software.ulpgc.matches.architecture.application.model.*;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Function;

public interface MatchmakingQueue {
    MatchSearch search(String requestId, String playerId, Instant now, Instant expiresAt, Function<MatchPlayers, Match> create);
    Optional<Match> cancel(String requestId);
}
