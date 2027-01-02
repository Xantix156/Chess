package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.*;

public final class CompleteMatchUseCase {
    private final GetMatchUseCase get;
    private final GameOutcomeReader games;
    private final RatingGateway ratings;

    public CompleteMatchUseCase(MatchRepository matches, GameOutcomeReader games, RatingGateway ratings) {
        get = new GetMatchUseCase(matches); this.games = games; this.ratings = ratings;
    }

    public CompletionResult execute(String id) {
        var result = get.execute(id);
        if (!result.succeeded()) return new CompletionResult(null, result.error());
        return new CompletionResult(complete(result.match()), null);
    }

    private MatchCompletion complete(Match match) {
        var outcome = games.read(match.gameId());
        if (outcome == MatchOutcome.ONGOING) return new MatchCompletion(false, null);
        if (outcome == MatchOutcome.DRAW) return new MatchCompletion(true, null);
        var players = match.players();
        boolean whiteWon = outcome == MatchOutcome.WHITE_WON;
        return new MatchCompletion(true, ratings.award(match.id(),
                whiteWon ? players.whitePlayerId() : players.blackPlayerId(),
                whiteWon ? players.blackPlayerId() : players.whitePlayerId()));
    }
}
