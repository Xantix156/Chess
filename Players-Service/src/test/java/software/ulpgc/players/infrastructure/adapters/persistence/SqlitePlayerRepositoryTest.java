package software.ulpgc.players.infrastructure.adapters.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.players.architecture.application.domain.DuplicatePlayerNameException;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.usecases.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class SqlitePlayerRepositoryTest {
    @TempDir Path directory;

    @Test
    void persistsProfilesAndFindsNamesIncludingNumericLookingNamesAndUnicode() {
        var repository = repository();
        for (String name : new String[]{"José ♟", "001", "O'Brien", "' OR 1=1 --"}) {
            Player player = player("id-" + name.hashCode(), name);
            repository.save(player);
            assertEquals(player, repository().findById(player.id()).orElseThrow());
            assertEquals(player, new FindPlayerByNameUseCase(repository()).execute(" " + name + " ").player());
        }
        assertTrue(repository.findByName(new PlayerName("missing")).isEmpty());
        assertTrue(repository.findById("' OR 1=1 --").isEmpty());
    }

    @Test
    void rejectsDuplicateInsertsAndRenamesWithoutOverwritingProfiles() {
        var repository = repository();
        Player first = player("first", "Ana").withElo(1250);
        Player second = player("second", "Berta");
        repository.save(first);
        repository.save(second);
        assertThrows(DuplicatePlayerNameException.class, () -> repository.save(player("third", "Ana")));
        assertEquals(PlayerError.NAME_ALREADY_EXISTS,
                new CreatePlayerUseCase(repository, () -> "fourth").execute(" Ana ").error());
        assertEquals(PlayerError.NAME_ALREADY_EXISTS,
                new UpdatePlayerUseCase(repository).execute(new UpdatePlayerUseCase.Input("second", "Ana")).error());
        assertEquals(first, repository().findByName(new PlayerName("Ana")).orElseThrow());
        assertEquals(second, repository().findById("second").orElseThrow());
    }

    @Test
    void renamingPreservesEloAndCreationDateAndReleasesThePreviousName() {
        var repository = repository();
        Player original = player("first", "Ana").withElo(0);
        repository.save(original);
        var update = new UpdatePlayerUseCase(repository);
        var renamed = update.execute(new UpdatePlayerUseCase.Input("first", "María"));
        assertTrue(renamed.succeeded());
        assertEquals(original.withName(new PlayerName("María")), repository().findById("first").orElseThrow());
        assertTrue(repository.findByName(original.name()).isEmpty());
        assertEquals(renamed, update.execute(new UpdatePlayerUseCase.Input("first", "María")));
        assertTrue(new CreatePlayerUseCase(repository, () -> "second").execute("Ana").succeeded());
    }

    @Test
    void schemaEnforcesInitialEloNonnegativeIntegersAndUniqueNamesForDirectSql() throws Exception {
        repository();
        try (var connection = DriverManager.getConnection(url()); var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO players (id, name, date) VALUES ('raw', 'Ana', '2026-10-27T00:00:00Z')");
            assertEquals(1000, repository().findById("raw").orElseThrow().elo());
            assertThrows(SQLException.class, () -> statement.executeUpdate("UPDATE players SET elo = -1 WHERE id = 'raw'"));
            assertThrows(SQLException.class, () -> statement.executeUpdate("UPDATE players SET elo = NULL WHERE id = 'raw'"));
            assertThrows(SQLException.class, () -> statement.executeUpdate("UPDATE players SET elo = 5.5 WHERE id = 'raw'"));
            assertThrows(SQLException.class, () -> statement.executeUpdate(
                    "INSERT INTO players (id, name, date) VALUES ('other', 'Ana', '2026-10-27T00:00:00Z')"));
            assertEquals(1000, repository().findById("raw").orElseThrow().elo());
        }
    }

    @Test
    void failedOrInvalidTransactionsRollbackAndDoNotCreateMissingPlayers() {
        var repository = repository();
        Player original = player("first", "Ana");
        repository.save(original);
        assertTrue(repository.update("missing", value -> { fail("Must not change an absent player"); return value; }).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> repository.update("first", value -> value.withElo(-1)));
        assertThrows(IllegalStateException.class, () -> repository.update("first", value -> { throw new IllegalStateException(); }));
        assertThrows(IllegalArgumentException.class, () -> repository.update("first",
                value -> new Player("changed", value.name(), value.createdAt(), value.elo())));
        assertEquals(original, repository().findById("first").orElseThrow());
        assertEquals(1025, repository.update("first", value -> value.withElo(1025)).orElseThrow().elo());
    }

    @Test
    void concurrentCreationOfTheSameNameOnlyInsertsOnePlayer() throws Exception {
        var first = new CreatePlayerUseCase(repository(), () -> "first");
        var second = new CreatePlayerUseCase(repository(), () -> "second");
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> { start.await(); return first.execute("Ana"); });
            var b = executor.submit(() -> { start.await(); return second.execute("Ana"); });
            start.countDown();
            var left = a.get(5, TimeUnit.SECONDS);
            var right = b.get(5, TimeUnit.SECONDS);
            assertNotEquals(left.succeeded(), right.succeeded());
            assertEquals(PlayerError.NAME_ALREADY_EXISTS, left.succeeded() ? right.error() : left.error());
        }
        try (var connection = DriverManager.getConnection(url()); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT count(*) FROM players")) {
            assertTrue(rows.next());
            assertEquals(1, rows.getInt(1));
        }
    }

    @Test
    void concurrentEloChangesUseTheCurrentValueWithoutLosingUpdates() throws Exception {
        var first = repository();
        var second = repository();
        first.save(player("first", "Ana"));
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> { start.await(); return first.update("first", value -> value.withElo(value.elo() + 25)); });
            var b = executor.submit(() -> { start.await(); return second.update("first", value -> value.withElo(value.elo() + 25)); });
            start.countDown();
            assertTrue(a.get(5, TimeUnit.SECONDS).isPresent());
            assertTrue(b.get(5, TimeUnit.SECONDS).isPresent());
        }
        assertEquals(1050, repository().findById("first").orElseThrow().elo());
    }

    @Test
    void incompatibleSchemasAreReportedWithoutReplacingTheExistingTable() throws Exception {
        try (var connection = DriverManager.getConnection(url()); var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE players (id INTEGER PRIMARY KEY, name INTEGER, date TEXT, elo NUMERIC)");
            statement.executeUpdate("INSERT INTO players VALUES (1, 'Ana', '2026-10-27T00:00:00Z', 1000)");
            assertThrows(IllegalStateException.class, this::repository);
            try (var rows = statement.executeQuery("SELECT name FROM players WHERE id = 1")) {
                assertTrue(rows.next());
                assertEquals("Ana", rows.getString(1));
            }
        }
    }

    @Test
    void unavailableDirectoriesAreReportedWithoutOverwritingExistingFiles() throws Exception {
        Path occupied = directory.resolve("occupied");
        Files.writeString(occupied, "original");
        assertThrows(RuntimeException.class, () -> SqlitePlayerRepository.open(occupied.resolve("players.db")));
        assertEquals("original", Files.readString(occupied));
    }

    private Player player(String id, String name) {
        return new Player(id, new PlayerName(name), Instant.parse("2026-10-27T23:59:59.123456789Z"));
    }

    private SqlitePlayerRepository repository() { return SqlitePlayerRepository.open(directory.resolve("players.db")); }
    private String url() { return "jdbc:sqlite:" + directory.resolve("players.db"); }
}
