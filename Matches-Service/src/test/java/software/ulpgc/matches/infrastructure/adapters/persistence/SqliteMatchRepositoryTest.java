package software.ulpgc.matches.infrastructure.adapters.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.matches.architecture.application.domain.DuplicateMatchGameException;
import software.ulpgc.matches.architecture.application.model.Match;
import software.ulpgc.matches.architecture.application.model.MatchPlayers;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class SqliteMatchRepositoryTest {
    @TempDir Path directory;

    @Test
    void reopenedRepositoryPreservesIdentifiersColorsAndExactDate() {
        Path path = directory.resolve("nested/matches.db");
        var original = match("match-1", "game' + ♟");
        SqliteMatchRepository.open(path).save(original);
        var reopened = SqliteMatchRepository.open(path);
        assertEquals(original, reopened.findById("match-1").orElseThrow());
        assertTrue(reopened.findById("missing").isEmpty());
        assertTrue(reopened.findById("' OR 1=1 --").isEmpty());
    }

    @Test
    void duplicateGameCannotOverwriteTheOriginalMatch() {
        var repository = SqliteMatchRepository.open(directory.resolve("matches.db"));
        var original = match("match-1", "game-1");
        repository.save(original);
        assertThrows(DuplicateMatchGameException.class, () -> repository.save(match("match-2", "game-1")));
        assertEquals(original, repository.findById("match-1").orElseThrow());
        assertTrue(repository.findById("match-2").isEmpty());
        repository.save(match("match-3", "GAME-1"));
        assertTrue(repository.findById("match-3").isPresent());
    }

    @Test
    void identifierCollisionsRemainInternalFailuresAndNeverReplaceAnEncounter() {
        var repository = SqliteMatchRepository.open(directory.resolve("matches.db"));
        var original = match("match-1", "game-1");
        repository.save(original);
        var failure = assertThrows(IllegalStateException.class, () -> repository.save(match("match-1", "game-2")));
        assertInstanceOf(SQLException.class, failure.getCause());
        assertEquals(original, repository.findById("match-1").orElseThrow());
    }

    @Test
    void schemaRejectsMissingIdentifiersAndIdenticalParticipants() throws Exception {
        Path path = directory.resolve("matches.db");
        SqliteMatchRepository.open(path);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + path);
             var statement = connection.prepareStatement("INSERT INTO matches VALUES (?, ?, ?, ?, ?)")) {
            for (String[] row : new String[][]{{"match-1", null, "white", "black"},
                    {"match-1", " ", "white", "black"}, {"", "game-1", "white", "black"},
                    {"match-1", "game-1", "", "black"}, {"match-1", "game-1", "same", "same"}}) {
                for (int i = 0; i < row.length; i++) statement.setString(i + 1, row[i]);
                statement.setString(5, Instant.now().toString());
                assertThrows(SQLException.class, () -> statement.executeUpdate());
            }
        }
    }

    private Match match(String id, String gameId) {
        return new Match(id, gameId, new MatchPlayers("Jugador ' ♟", "player-black"), Instant.parse("2027-01-02T00:00:00.123456789Z"));
    }
}
