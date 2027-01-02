package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.*;
import static software.ulpgc.matches.architecture.application.model.MatchActionResult.Error.*;

public final class ApplyMatchActionUseCase {
    private final MatchRepository matches;
    private final GameActionGateway games;
    private final CompleteMatchUseCase complete;

    public ApplyMatchActionUseCase(MatchRepository matches, GameActionGateway games, CompleteMatchUseCase complete) {
        this.matches = matches; this.games = games; this.complete = complete;
    }

    public MatchActionResult execute(Input input) {
        if (input == null || input.matchId() == null || input.playerId() == null || input.playerId().isBlank() || input.action() == null) {
            return MatchActionResult.failure(INVALID_INPUT);
        }
        var stored = matches.findById(input.matchId());
        if (stored.isEmpty()) return MatchActionResult.failure(MATCH_NOT_FOUND);
        var match = stored.get();
        boolean white = match.players().whitePlayerId().equals(input.playerId());
        if (!white && !match.players().blackPlayerId().equals(input.playerId())) return MatchActionResult.failure(NOT_PARTICIPANT);
        var result = games.apply(match.gameId(), white, input.action());
        if (result.error() == null && (input.action() == MatchAction.RESIGN || input.action() == MatchAction.ACCEPT_DRAW)) complete.execute(match.id());
        return result;
    }

    public record Input(String matchId, String playerId, MatchAction action) {}
}
