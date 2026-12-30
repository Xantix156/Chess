package software.ulpgc.chess.architecture.application.usecases;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class UpdateGameUseCaseTest {
    private final Position before = new Position(Board.initial(),
            new State(Color.White, true, true, true, true, null, 0, 1));
    private final Position after = new Position(new Board(Map.of()),
            new State(Color.Black, false, false, false, false, null, 5, 4));

    @Test
    void updatesThePositionKeepingTheIdentifier() {
        var repository = new StubRepository();
        var result = new UpdateGameUseCase(repository, value -> after).execute("game-1", "position");
        assertTrue(result.succeeded());
        assertEquals("game-1", result.game().id());
        assertSame(after, result.game().position());
        assertSame(result.game(), repository.game);
        assertSame(before, repository.original.position());
    }

    @Test
    void doesNotCreateMissingGames() {
        var repository = new StubRepository();
        var update = new UpdateGameUseCase(repository, value -> { fail("Must not parse missing games"); return after; });
        assertEquals(GameError.GAME_NOT_FOUND, update.execute("missing", "position").error());
        assertSame(repository.original, repository.game);
    }

    @Test
    void unreadableOrMissingInputDoesNotOverwriteTheGame() {
        var repository = new StubRepository();
        var update = new UpdateGameUseCase(repository, value -> { throw new IllegalArgumentException(); });
        assertEquals(GameError.INVALID_POSITION, update.execute("game-1", "bad position").error());
        assertEquals(GameError.INVALID_POSITION, update.execute("game-1", null).error());
        assertSame(repository.original, repository.game);
    }

    @Test
    void capturesStorageFailures() {
        var repository = new StubRepository() {
            @Override public void save(Game game) { throw new IllegalStateException(); }
        };
        assertEquals(GameError.INTERNAL_ERROR,
                new UpdateGameUseCase(repository, value -> after).execute("game-1", "position").error());
        var brokenRead = new StubRepository() {
            @Override public Optional<Game> findById(String id) { throw new IllegalStateException(); }
        };
        assertEquals(GameError.INTERNAL_ERROR,
                new UpdateGameUseCase(brokenRead, value -> after).execute("game-1", "position").error());
    }

    private class StubRepository implements GameRepository {
        final Game original = new Game("game-1", before);
        Game game = original;
        @Override public void save(Game game) { this.game = game; }
        @Override public Optional<Game> findById(String id) {
            return "game-1".equals(id) ? Optional.of(game) : Optional.empty();
        }
        @Override public Optional<Game> update(String id, java.util.function.UnaryOperator<Game> change) {
            return findById(id).map(current -> { Game next = change.apply(current); save(next); return next; });
        }
    }
}
