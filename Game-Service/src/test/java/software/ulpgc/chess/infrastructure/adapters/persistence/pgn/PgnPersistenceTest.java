package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.ports.GameRepository;
import software.ulpgc.chess.architecture.application.usecases.*;
import software.ulpgc.chess.infrastructure.adapters.*;
import software.ulpgc.chess.infrastructure.adapters.persistence.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PgnPersistenceTest {
    private static final String INITIAL = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private final MoveRules rules = new MoveRules();
    private final FenPositionDeserializer positions = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
    private final PgnGameSerializer writer = new PgnGameSerializer(rules);
    private final PgnGameDeserializer reader = new PgnGameDeserializer(positions, rules);
    @TempDir Path directory;

    @Test
    void storesTheSevenHeadersSanResultAndExactHistoryDates() {
        Game game = initial();
        for (String[] move : new String[][]{{"f2", "f3"}, {"e7", "e5"}, {"g2", "g4"}, {"d8", "h4"}}) {
            game = play(game, move(move[0], move[1]));
        }
        String pgn = writer.serialize(game);
        assertTrue(pgn.startsWith("[Event \"Casual Game\"]\n[Site \"?\"]\n[Date \"2026.10.27\"]\n"));
        assertTrue(pgn.contains("[Round \"-\"]\n[White \"?\"]\n[Black \"?\"]\n[Result \"0-1\"]"));
        assertTrue(pgn.contains("1. f3"));
        assertTrue(pgn.contains("1... e5"));
        assertTrue(pgn.contains("Qh4#"));
        assertTrue(pgn.stripTrailing().endsWith("0-1"));
        assertTrue(pgn.lines().filter(line -> !line.startsWith("[")).allMatch(line -> line.length() < 80));
        assertEquals(game, reader.deserialize(pgn));
    }

    @Test
    void emptyAndCustomStartingPositionsAreRestoredWithTheirTurnAndCounters() {
        for (String fen : List.of(INITIAL, "7k/8/8/8/8/8/8/K7 b - - 17 42", "7k/5Q2/5K2/8/8/8/8/8 b - - 0 1")) {
            Game game = new Game("game-1", positions.deserialize(fen), List.of(), Instant.parse("2026-10-27T22:00:00Z"));
            String pgn = writer.serialize(game);
            assertEquals(game, reader.deserialize(pgn));
            if (!fen.equals(INITIAL)) {
                assertTrue(pgn.contains("[SetUp \"1\"]"));
                assertTrue(pgn.contains("[FEN \"" + fen + "\"]"));
            }
        }
        assertTrue(writer.serialize(new Game("draw", positions.deserialize("7k/5Q2/5K2/8/8/8/8/8 b - - 0 1")))
                .stripTrailing().endsWith("1/2-1/2"));
    }

    @Test
    void storesOneContinuousGameAndRejectsMultipleGamesInOneFile() {
        Game game = play(play(initial(), move("e2", "e4")), move("e7", "e5"));
        String pgn = writer.serialize(game);
        assertEquals(1, pgn.lines().filter(line -> line.startsWith("[Event ")).count());
        assertEquals(game, reader.deserialize(pgn));
        assertThrows(IllegalArgumentException.class, () -> reader.deserialize(pgn + writer.serialize(initial())));
    }

    @Test
    void everyPromotionPreservesTheOriginalChoiceIncludingTheDefaultQueen() {
        List<Promotion> choices = new ArrayList<>(Arrays.asList(Promotion.values()));
        choices.add(null);
        for (Color color : Color.values()) {
            String fen = color == Color.White ? "7k/1P6/8/8/8/8/8/K7 w - - 0 1" : "7k/8/8/8/8/8/1p6/K7 b - - 0 1";
            for (Promotion choice : choices) {
                Game game = new Game("promotion", positions.deserialize(fen));
                Move move = new Move(Square.at(color == Color.White ? "b7" : "b2"), Square.at(color == Color.White ? "b8" : "b1"), choice);
                game = play(game, move);
                assertEquals(game, reader.deserialize(writer.serialize(game)));
            }
        }
    }

    @Test
    void rejectsMalformedOrInconsistentPgnInsteadOfReconstructingAnotherGame() {
        String valid = writer.serialize(play(initial(), move("e2", "e4")));
        List<String> invalid = List.of("", valid.replace("1. e4", "1. e5"), valid.replace("1. e4", "2. e4"),
                valid.replace("[Result \"*\"]", "[Result \"1-0\"]"),
                valid.replace("[StorageVersion \"1\"]", "[StorageVersion \"2\"]"),
                valid.replaceFirst("%timestamp [^]]+", "%timestamp invalid"),
                "[Event \"duplicate\"]\n" + valid, valid.stripTrailing().substring(0, valid.stripTrailing().length() - 1),
                valid.replace("1. e4", "1. e4 (1. d4)"));
        for (String data : invalid) assertThrows(RuntimeException.class, () -> reader.deserialize(data));
    }

    @Test
    void tagEscapingPreservesQuotesAndBackslashes() {
        Game game = new Game("a\\\"b", initial().position());
        assertEquals(game, reader.deserialize(writer.serialize(game)));
    }

    @Test
    void illegalStoredHistoryIsReportedAsInvalidPersistenceData() {
        Game original = initial();
        GameEvent invalid = new GameEvent(move("e2", "e5"), original.position(), original.createdAt());
        Game corrupted = new Game(original.id(), original.initialPosition(), List.of(invalid), original.createdAt());
        assertThrows(IllegalArgumentException.class, () -> writer.serialize(corrupted));
    }

    @Test
    void ignoresLegacyJsonFilesWithoutMigratingOrModifyingThem() throws Exception {
        Path legacy = directory.resolve("ga/game-1.json");
        String old = "{\"version\":1,\"id\":\"game-1\",\"history\":[]}";
        Files.createDirectories(legacy.getParent());
        Files.writeString(legacy, old);
        GameRepository repository = GamePersistence.open(directory, positions);
        assertTrue(repository.findById("game-1").isEmpty());
        assertEquals(GameError.GAME_NOT_FOUND,
                new MakeMoveUseCase(repository, rules).execute("game-1", move("e2", "e4")).error());
        assertFalse(Files.exists(pgnFile()));
        assertEquals(old, Files.readString(legacy));
        repository.save(initial());
        assertEquals(initial(), repository.findById("game-1").orElseThrow());
        assertEquals(old, Files.readString(legacy));
    }

    @Test
    void rejectsJsonEvenWhenStoredWithAPgnExtension() throws Exception {
        String json = "{\"version\":1,\"id\":\"game-1\",\"history\":[]}";
        Files.createDirectories(pgnFile().getParent());
        Files.writeString(pgnFile(), json);
        var repository = GamePersistence.open(directory, positions);
        assertEquals(GameError.INTERNAL_ERROR, new GetGameUseCase(repository).execute("game-1").error());
        assertEquals(GameError.INTERNAL_ERROR,
                new MakeMoveUseCase(repository, rules).execute("game-1", move("e2", "e4")).error());
        assertEquals(json, Files.readString(pgnFile()));
    }

    private Game initial() {
        return new Game("game-1", positions.deserialize(INITIAL), List.of(), Instant.parse("2026-10-27T23:59:59.123456789Z"));
    }

    private Game play(Game game, Move move) {
        return game.add(move, position -> rules.apply(position, move));
    }

    private Move move(String from, String to) { return new Move(Square.at(from), Square.at(to)); }

    private Path pgnFile() { return directory.resolve("ga/game-1.pgn"); }

}
