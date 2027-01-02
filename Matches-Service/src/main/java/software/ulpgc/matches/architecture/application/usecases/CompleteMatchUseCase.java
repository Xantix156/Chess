package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.*;

public final class CompleteMatchUseCase {
    private final GetMatchUseCase get;
    private final GameOutcomeReader games;
    private final RatingGateway ratings;
    private final ArchiveMatchUseCase archive;

    public CompleteMatchUseCase(MatchRepository matches, GameOutcomeReader games, RatingGateway ratings) {
        this(matches, games, ratings, null);
    }

    public CompleteMatchUseCase(MatchRepository matches, GameOutcomeReader games, RatingGateway ratings, ArchiveMatchUseCase archive) {
        get = new GetMatchUseCase(matches); this.games = games; this.ratings = ratings;
        this.archive = archive;
    }

    public CompletionResult execute(String id) {
        var result = get.execute(id);
        if (!result.succeeded()) return new CompletionResult(null, result.error());
        return new CompletionResult(complete(result.match()), null);
    }

    private MatchCompletion complete(Match match) {
        var outcome = games.read(match.gameId());
        if (outcome == MatchOutcome.ONGOING) return new MatchCompletion(false, null);
        if (archive != null) archive.execute(match, outcome);
        if (outcome == MatchOutcome.DRAW) return new MatchCompletion(true, null);
        var players = match.players();
        boolean whiteWon = outcome == MatchOutcome.WHITE_WON;
        return new MatchCompletion(true, ratings.award(match.id(),
                whiteWon ? players.whitePlayerId() : players.blackPlayerId(),
                whiteWon ? players.blackPlayerId() : players.whitePlayerId()));
    }
}
