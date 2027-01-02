package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.domain.SearchConflictException;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.*;
import java.time.Clock;
import java.time.Duration;

public final class FindMatchUseCase {
    public record Input(String requestId, String playerId) {}
    private final MatchmakingQueue queue;
    private final PlayerDirectory players;
    private final GameCreator games;
    private final MatchIdGenerator identifiers;
    private final Clock clock;

    public FindMatchUseCase(MatchmakingQueue queue, PlayerDirectory players, GameCreator games, MatchIdGenerator identifiers, Clock clock) {
        this.queue = queue;
        this.players = players;
        this.games = games;
        this.identifiers = identifiers;
        this.clock = clock;
    }

    public MatchmakingResult execute(Input input) {
        if (input == null || input.requestId() == null || input.requestId().isBlank()
                || input.playerId() == null || input.playerId().isBlank()) return MatchmakingResult.failure(MatchmakingError.INVALID_INPUT);
        if (!players.exists(input.playerId())) return MatchmakingResult.failure(MatchmakingError.PLAYER_NOT_FOUND);
        var now = clock.instant();
        try {
            return MatchmakingResult.success(queue.search(input.requestId(), input.playerId(), now, now.plus(Duration.ofSeconds(30)),
                    participants -> new Match(identifiers.next(), games.create(), participants, clock.instant())));
        } catch (SearchConflictException exception) {
            return MatchmakingResult.failure(MatchmakingError.SEARCH_CONFLICT);
        }
    }
}
