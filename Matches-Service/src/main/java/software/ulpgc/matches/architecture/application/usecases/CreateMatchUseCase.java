package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.domain.DuplicateMatchGameException;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.MatchIdGenerator;
import software.ulpgc.matches.architecture.application.ports.MatchRepository;

public final class CreateMatchUseCase {
    public record Input(String gameId, String whitePlayerId, String blackPlayerId) {}

    private final MatchRepository matches;
    private final MatchIdGenerator identifiers;

    public CreateMatchUseCase(MatchRepository matches, MatchIdGenerator identifiers) {
        this.matches = matches;
        this.identifiers = identifiers;
    }

    public MatchResult execute(Input input) {
        if (input == null || input.gameId() == null || input.gameId().isBlank()) return MatchResult.failure(MatchError.INVALID_INPUT);
        MatchPlayers players;
        try {
            players = new MatchPlayers(input.whitePlayerId(), input.blackPlayerId());
        } catch (IllegalArgumentException exception) {
            return MatchResult.failure(MatchError.INVALID_INPUT);
        }
        return create(input.gameId(), players);
    }

    private MatchResult create(String gameId, MatchPlayers players) {
        var match = new Match(identifiers.next(), gameId, players);
        try {
            matches.save(match);
            return MatchResult.success(match);
        } catch (DuplicateMatchGameException exception) {
            return MatchResult.failure(MatchError.GAME_ALREADY_MATCHED);
        }
    }
}
