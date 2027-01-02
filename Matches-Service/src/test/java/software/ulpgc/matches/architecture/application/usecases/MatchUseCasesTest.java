package software.ulpgc.matches.architecture.application.usecases;

import org.junit.jupiter.api.Test;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.MatchRepository;
import software.ulpgc.matches.support.MatchRepositoryStub;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class MatchUseCasesTest {
    @Test
    void createsAndRetrievesAnEncounterWithoutDependingOnOtherServices() {
        var repository = new MatchRepositoryStub();
        var create = new CreateMatchUseCase(repository, () -> "match-1");
        var result = create.execute(new CreateMatchUseCase.Input("game-1", "player-1", "player-2"));
        assertTrue(result.succeeded());
        assertEquals("match-1", result.match().id());
        assertEquals("game-1", result.match().gameId());
        assertEquals(new MatchPlayers("player-1", "player-2"), result.match().players());
        assertEquals(result, new GetMatchUseCase(repository).execute("match-1"));
    }

    @Test
    void invalidInputNeverAllocatesAnIdentifierOrWritesToStorage() {
        var create = new CreateMatchUseCase(new UnusedRepository(), () -> fail("Must validate before generating IDs"));
        assertEquals(MatchError.INVALID_INPUT, create.execute(null).error());
        assertEquals(MatchError.INVALID_INPUT, create.execute(new CreateMatchUseCase.Input("game-1", "same", "same")).error());
        for (String id : new String[]{null, "", "  "}) {
            assertEquals(MatchError.INVALID_INPUT, create.execute(new CreateMatchUseCase.Input(id, "white", "black")).error());
            assertEquals(MatchError.INVALID_INPUT, create.execute(new CreateMatchUseCase.Input("game-1", id, "black")).error());
            assertEquals(MatchError.INVALID_INPUT, create.execute(new CreateMatchUseCase.Input("game-1", "white", id)).error());
        }
    }

    @Test
    void oneGameCannotBeAssignedToTwoMatchesOrOverwriteTheOriginal() {
        var repository = new MatchRepositoryStub();
        var sequence = new AtomicInteger();
        var create = new CreateMatchUseCase(repository, () -> "match-" + sequence.incrementAndGet());
        var input = new CreateMatchUseCase.Input("game-1", "white", "black");
        var original = create.execute(input);
        assertEquals(MatchError.GAME_ALREADY_MATCHED, create.execute(input).error());
        assertEquals(original, new GetMatchUseCase(repository).execute("match-1"));
        assertTrue(repository.findById("match-2").isEmpty());
        assertTrue(create.execute(new CreateMatchUseCase.Input("game-2", "white", "black")).succeeded());
    }

    @Test
    void missingMatchesAreReportedWithoutCreatingAnything() {
        var get = new GetMatchUseCase(new MatchRepositoryStub());
        for (String id : new String[]{null, "", " ", "missing"}) assertEquals(MatchError.MATCH_NOT_FOUND, get.execute(id).error());
        var unused = new GetMatchUseCase(new UnusedRepository());
        assertEquals(MatchError.MATCH_NOT_FOUND, unused.execute(" ").error());
    }

    @Test
    void internalFailuresPropagateInsteadOfBecomingInvalidInput() {
        var failure = new IllegalArgumentException("identifier failure");
        var create = new CreateMatchUseCase(new UnusedRepository(), () -> { throw failure; });
        var input = new CreateMatchUseCase.Input("game-1", "white", "black");
        assertSame(failure, assertThrows(IllegalArgumentException.class, () -> create.execute(input)));
        MatchRepository broken = new MatchRepository() {
            @Override public void save(Match match) { throw failure; }
            @Override public Optional<Match> findById(String id) { throw failure; }
        };
        assertSame(failure, assertThrows(IllegalArgumentException.class,
                () -> new CreateMatchUseCase(broken, () -> "match-1").execute(input)));
        assertSame(failure, assertThrows(IllegalArgumentException.class, () -> new GetMatchUseCase(broken).execute("match-1")));
    }

    private static final class UnusedRepository implements MatchRepository {
        @Override public void save(Match match) { fail("Must not write invalid input"); }
        @Override public Optional<Match> findById(String id) { return fail("Must not query missing identifiers"); }
    }
}
