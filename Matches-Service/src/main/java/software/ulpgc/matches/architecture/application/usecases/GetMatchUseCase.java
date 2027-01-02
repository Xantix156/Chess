package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.model.MatchError;
import software.ulpgc.matches.architecture.application.model.MatchResult;
import software.ulpgc.matches.architecture.application.ports.MatchRepository;

public final class GetMatchUseCase {
    private final MatchRepository matches;

    public GetMatchUseCase(MatchRepository matches) {
        this.matches = matches;
    }

    public MatchResult execute(String id) {
        if (id == null || id.isBlank()) return MatchResult.failure(MatchError.MATCH_NOT_FOUND);
        return matches.findById(id).map(MatchResult::success)
                .orElseGet(() -> MatchResult.failure(MatchError.MATCH_NOT_FOUND));
    }
}
