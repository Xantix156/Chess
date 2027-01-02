package software.ulpgc.matches.architecture.application.usecases;

import org.junit.jupiter.api.Test;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.support.MatchRepositoryStub;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class CompleteMatchUseCaseTest {
    @Test
    void usesTheAuthoritativeGameWinnerAndNeverRatesOngoingGamesOrDraws() {
        var matches = new MatchRepositoryStub();
        matches.save(new Match("m", "g", new MatchPlayers("w", "b")));
        for (var outcome : MatchOutcome.values()) {
            var calls = new AtomicInteger();
            var useCase = new CompleteMatchUseCase(matches, id -> { assertEquals("g", id); return outcome; }, (id, winner, loser) -> {
                calls.incrementAndGet();
                assertEquals("m", id);
                assertEquals(outcome == MatchOutcome.WHITE_WON ? "w" : "b", winner);
                assertEquals(outcome == MatchOutcome.WHITE_WON ? "b" : "w", loser);
                return new RatingChange(id, winner, loser, 50);
            });
            var result = useCase.execute("m");
            assertNull(result.error());
            assertEquals(outcome != MatchOutcome.ONGOING, result.completion().finished());
            assertEquals(outcome == MatchOutcome.WHITE_WON || outcome == MatchOutcome.BLACK_WON ? 1 : 0, calls.get());
            assertEquals(MatchError.MATCH_NOT_FOUND, useCase.execute("absent").error());
        }
    }
}
