package software.ulpgc.chess.architecture.application.usecases;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

import java.util.Optional;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.*;

class MakeMoveUseCaseTest {
    private final Game initial = new Game("game-1", new Position(Board.initial(),
            new State(Color.White, true, true, true, true, null, 0, 1)));

    @Test
    void appliesAndSavesUsingOnlyTheRepositoryPort() {
        var repository = new StubRepository();
        var cases = new MakeMoveUseCase(repository, new MoveRules());
        var result = cases.execute("game-1", new Move(Square.at("e2"), Square.at("e4")));
        assertTrue(result.succeeded());
        assertEquals(initial.id(), result.game().id());
        assertSame(result.game(), repository.current);
        assertEquals(Color.Black, result.game().position().state().turn());
        Game after = repository.current;
        assertEquals(GameError.WRONG_TURN,
                cases.execute("game-1", new Move(Square.at("d2"), Square.at("d4"))).error());
        assertSame(after, repository.current);
    }

    @Test
    void missingGameIsNotCreatedAndStorageFailureIsCaptured() {
        var repository = new StubRepository();
        var cases = new MakeMoveUseCase(repository, new MoveRules());
        assertEquals(GameError.GAME_NOT_FOUND, cases.execute("missing", null).error());
        assertSame(initial, repository.current);
        var broken = new StubRepository() {
            @Override public Optional<Game> update(String id, UnaryOperator<Game> change) { throw new IllegalStateException(); }
        };
        assertEquals(GameError.INTERNAL_ERROR, new MakeMoveUseCase(broken, new MoveRules()).execute("game-1", null).error());
    }

    private class StubRepository implements GameRepository {
        Game current = initial;
        @Override public void save(Game game) { current = game; }
        @Override public Optional<Game> findById(String id) { return initial.id().equals(id) ? Optional.of(current) : Optional.empty(); }
        @Override public Optional<Game> update(String id, UnaryOperator<Game> change) {
            return findById(id).map(game -> { Game next = change.apply(game); save(next); return next; });
        }
    }
}
