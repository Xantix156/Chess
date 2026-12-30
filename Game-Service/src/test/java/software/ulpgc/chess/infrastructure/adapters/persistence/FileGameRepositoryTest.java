package software.ulpgc.chess.infrastructure.adapters.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.ports.GameRepository;
import software.ulpgc.chess.architecture.application.usecases.*;
import software.ulpgc.chess.infrastructure.adapters.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class FileGameRepositoryTest {
    private static final String INITIAL = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    @TempDir Path directory;
    private final Gson gson = new GsonBuilder().serializeNulls().setStrictness(Strictness.STRICT).create();
    private final FenPositionDeserializer positions = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());

    @Test
    void restoresDatesMovesAndReplacedPositionsWithANewRepositoryInstance() {
        GameRepository repository = repository();
        Game original = new Game("game-1", positions.deserialize(INITIAL));
        repository.save(original);
        Game played = new MakeMoveUseCase(repository, new MoveRules()).execute("game-1", move("e2", "e4")).game();
        Game edited = new UpdateGameUseCase(repository, positions).execute("game-1", INITIAL).game();
        Game restored = repository().findById("game-1").orElseThrow();

        assertEquals(edited, restored);
        assertEquals(original.createdAt(), restored.createdAt());
        assertEquals(2, restored.history().size());
        assertEquals(played.position(), restored.positions().get(1));
        assertEquals(original.position(), restored.position());
        assertEquals(1, restored.moves().size());
    }

    @ParameterizedTest
    @CsvSource({
            "'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1',e2,e4,",
            "'4k3/8/8/8/8/8/8/4K2R w K - 5 12',e1,g1,",
            "'4k2r/8/8/8/8/8/8/4K3 b k - 5 12',e8,g8,",
            "'7k/8/8/3pP3/8/8/8/K7 w - d6 3 12',e5,d6,",
            "'7k/8/8/8/3Pp3/8/8/K7 b - d3 3 12',e4,d3,",
            "'7k/1P6/8/8/8/8/8/K7 w - - 0 1',b7,b8,Knight"
    })
    void preservesEveryStateFieldAndSpecialMove(String fen, String from, String to, Promotion promotion) {
        GameRepository repository = repository();
        repository.save(new Game("special", positions.deserialize(fen)));
        Move move = new Move(Square.at(from), Square.at(to), promotion);
        var result = new MakeMoveUseCase(repository, new MoveRules()).execute("special", move);
        assertTrue(result.succeeded(), () -> String.valueOf(result.error()));
        assertEquals(result.game(), repository().findById("special").orElseThrow());
        assertEquals(move, repository().findById("special").orElseThrow().moves().getFirst());
    }

    @Test
    void failedMovesAndSerializationDoNotOverwriteStoredData() {
        GameRepository repository = repository();
        repository.save(new Game("game-1", positions.deserialize(INITIAL)));
        FileGameStore store = new FileGameStore(directory);
        String before = store.load("game-1").orElseThrow();
        assertEquals(GameError.INVALID_MOVE,
                new MakeMoveUseCase(repository, new MoveRules()).execute("game-1", move("e2", "e5")).error());
        assertEquals(before, store.load("game-1").orElseThrow());

        var broken = new StoredGameRepository(store, game -> { throw new IllegalStateException("Cannot serialize"); },
                new JsonGameDeserializer(gson, positions));
        assertEquals(GameError.INTERNAL_ERROR,
                new MakeMoveUseCase(broken, new MoveRules()).execute("game-1", move("e2", "e4")).error());
        assertEquals(before, store.load("game-1").orElseThrow());
    }

    @Test
    void twoRepositoryInstancesCannotApplyTwoWhiteMovesToTheSameTurn() throws Exception {
        repository().save(new Game("game-1", positions.deserialize(INITIAL)));
        var first = new MakeMoveUseCase(repository(), new MoveRules());
        var second = new MakeMoveUseCase(repository(), new MoveRules());
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> { start.await(); return first.execute("game-1", move("e2", "e4")); });
            var b = executor.submit(() -> { start.await(); return second.execute("game-1", move("d2", "d4")); });
            start.countDown();
            var left = a.get(5, TimeUnit.SECONDS);
            var right = b.get(5, TimeUnit.SECONDS);
            assertNotEquals(left.succeeded(), right.succeeded());
            assertEquals(GameError.WRONG_TURN, left.succeeded() ? right.error() : left.error());
        }
        Game restored = repository().findById("game-1").orElseThrow();
        assertEquals(1, restored.history().size());
        assertEquals(Color.Black, restored.position().state().turn());
    }

    @Test
    void corruptOrUnsupportedFilesAreReportedWithoutBeingOverwritten() {
        FileGameStore store = new FileGameStore(directory);
        for (String invalid : new String[]{"{", "{}", "{\"version\":2,\"history\":[]}"}) {
            store.save("broken", invalid);
            assertEquals(GameError.INTERNAL_ERROR, new GetGameUseCase(repository()).execute("broken").error());
            assertEquals(GameError.INTERNAL_ERROR,
                    new MakeMoveUseCase(repository(), new MoveRules()).execute("broken", move("e2", "e4")).error());
            assertEquals(invalid, store.load("broken").orElseThrow());
        }
    }

    @Test
    void handlesMissingGamesAndRejectsIdentifiersThatAreNotFileNames() throws Exception {
        FileGameStore store = new FileGameStore(directory);
        assertTrue(store.load("missing").isEmpty());
        assertTrue(store.update("missing", value -> { fail("Must not update an absent game"); return value; }).isEmpty());
        for (String id : new String[]{"../escape", "..", "a/b", "a\\b", "", "C:escape"}) {
            assertTrue(store.load(id).isEmpty());
            assertTrue(store.update(id, value -> value).isEmpty());
            assertThrows(IllegalArgumentException.class, () -> store.save(id, "data"));
        }
        try (var files = Files.walk(directory)) {
            assertTrue(files.noneMatch(path -> path.toString().endsWith(".json") || path.toString().endsWith(".tmp")));
        }
    }

    @Test
    void anUnavailableStorageDirectoryIsAnApplicationError() throws Exception {
        Path unavailable = directory.resolve("not-a-directory");
        Files.writeString(unavailable, "existing file");
        var broken = new StoredGameRepository(new FileGameStore(unavailable), new JsonGameSerializer(gson),
                new JsonGameDeserializer(gson, positions));
        assertEquals(GameError.INTERNAL_ERROR,
                new CreateGameUseCase(broken, positions, () -> "game-1").execute(INITIAL).error());
        assertEquals("existing file", Files.readString(unavailable));
    }

    private GameRepository repository() {
        return new StoredGameRepository(new FileGameStore(directory), new JsonGameSerializer(gson),
                new JsonGameDeserializer(gson, positions));
    }

    private Move move(String from, String to) {
        return new Move(Square.at(from), Square.at(to));
    }
}
