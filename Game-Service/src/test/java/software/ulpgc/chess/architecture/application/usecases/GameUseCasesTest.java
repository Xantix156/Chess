package software.ulpgc.chess.architecture.application.usecases;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.architecture.application.model.Board;
import software.ulpgc.chess.architecture.application.model.Color;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.Position;
import software.ulpgc.chess.architecture.application.model.State;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GameUseCasesTest {
    private final Position position = new Position(new Board(Map.of()),
            new State(Color.White, false, false, false, false, null, 0, 1));

    @Test
    void createsAndRetrievesUsingOnlyInjectedPorts() {
        StubRepository repository = new StubRepository();
        CreateGameUseCase create = new CreateGameUseCase(repository, input -> {
            assertEquals("custom position", input);
            return position;
        }, () -> "game-1");

        var created = create.execute("custom position");
        var retrieved = new GetGameUseCase(repository).execute("game-1");

        assertTrue(created.succeeded());
        assertEquals("game-1", created.game().id());
        assertSame(position, created.game().position());
        assertSame(created.game(), retrieved.game());
        assertNull(retrieved.error());
    }

    @Test
    void unreadablePositionDoesNotCreateAGame() {
        StubRepository repository = new StubRepository();
        CreateGameUseCase create = new CreateGameUseCase(repository, input -> {
            throw new IllegalArgumentException("unreadable");
        }, () -> "game-1");

        assertEquals(GameError.INVALID_POSITION, create.execute("bad position").error());
        assertTrue(repository.games.isEmpty());
    }

    @Test
    void missingPositionDoesNotReachTheDeserializer() {
        CreateGameUseCase create = new CreateGameUseCase(new StubRepository(), input -> {
            fail("The deserializer must not receive missing input");
            return position;
        }, () -> "game-1");

        assertEquals(GameError.INVALID_POSITION, create.execute(null).error());
        assertEquals(GameError.INVALID_POSITION, create.execute(" ").error());
    }

    @Test
    void absentGameReturnsAnApplicationError() {
        var result = new GetGameUseCase(new StubRepository()).execute("missing");

        assertFalse(result.succeeded());
        assertNull(result.game());
        assertEquals(GameError.GAME_NOT_FOUND, result.error());
    }

    @Test
    void repositoryFailuresAreCapturedByTheUseCases() {
        GameRepository broken = new GameRepository() {
            @Override
            public void save(Game game) {
                throw new IllegalStateException("storage unavailable");
            }

            @Override
            public Optional<Game> findById(String id) {
                throw new IllegalStateException("storage unavailable");
            }

            @Override
            public Optional<Game> update(String id, java.util.function.UnaryOperator<Game> change) {
                throw new IllegalStateException("storage unavailable");
            }
        };

        var create = new CreateGameUseCase(broken, input -> position, () -> "game-1");
        assertEquals(GameError.INTERNAL_ERROR, create.execute("position").error());
        assertEquals(GameError.INTERNAL_ERROR, new GetGameUseCase(broken).execute("game-1").error());
    }

    private static class StubRepository implements GameRepository {
        private final Map<String, Game> games = new HashMap<>();

        @Override
        public void save(Game game) {
            games.put(game.id(), game);
        }

        @Override
        public Optional<Game> findById(String id) {
            return Optional.ofNullable(games.get(id));
        }

        @Override
        public Optional<Game> update(String id, java.util.function.UnaryOperator<Game> change) {
            return findById(id).map(current -> { Game next = change.apply(current); save(next); return next; });
        }
    }
}
