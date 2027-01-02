package software.ulpgc.players.architecture.application.usecases;

import software.ulpgc.players.architecture.application.domain.*;
import software.ulpgc.players.architecture.application.model.RatingResult;
import software.ulpgc.players.architecture.application.ports.RatingRepository;
import static software.ulpgc.players.architecture.application.model.RatingResult.Error.*;

public final class AwardRatingUseCase {
    private final RatingRepository ratings;
    private final RatingPolicy policy = new RatingPolicy();

    public AwardRatingUseCase(RatingRepository ratings) { this.ratings = ratings; }

    public RatingResult execute(Input input) {
        if (input == null || missing(input.matchId()) || missing(input.winnerId()) || missing(input.loserId())
                || input.winnerId().equals(input.loserId())) return RatingResult.failure(INVALID_INPUT);
        try {
            return ratings.apply(input.matchId(), input.winnerId(), input.loserId(), policy::apply)
                    .map(RatingResult::success).orElseGet(() -> RatingResult.failure(PLAYER_NOT_FOUND));
        } catch (RatingConflictException exception) { return RatingResult.failure(RESULT_CONFLICT); }
    }

    private boolean missing(String value) { return value == null || value.isBlank(); }
    public record Input(String matchId, String winnerId, String loserId) {}
}
