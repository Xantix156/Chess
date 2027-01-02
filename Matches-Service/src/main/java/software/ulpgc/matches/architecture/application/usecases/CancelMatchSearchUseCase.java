package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.model.Match;
import software.ulpgc.matches.architecture.application.ports.MatchmakingQueue;
import java.util.Optional;

public final class CancelMatchSearchUseCase {
    private final MatchmakingQueue queue;
    public CancelMatchSearchUseCase(MatchmakingQueue queue) { this.queue = queue; }
    public Optional<Match> execute(String requestId) {
        return requestId == null || requestId.isBlank() ? Optional.empty() : queue.cancel(requestId);
    }
}
