package software.ulpgc.players.infrastructure.adapters.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.usecases.LoginUseCase;
import software.ulpgc.players.infrastructure.adapters.Argon2PasswordVerifier;
import java.nio.file.*;
import java.sql.DriverManager;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.players.support.AccountFixtures.*;

class LegacyMigrationTest {
    @TempDir Path directory;

    @Test
    void migrationPreservesCredentialsAndExistingProfilesAndIsRepeatable() throws Exception {
        Path target = directory.resolve("players.db"), legacy = directory.resolve("authentication.db");
        var profiles = SqlitePlayerRepository.open(target);
        var previous = new Player("existing-player", new PlayerName("Ana"), Instant.parse("2026-01-01T00:00:00Z"), 1740);
        profiles.save(previous);
        profiles.save(new Player("unclaimed", new PlayerName("Other"), previous.createdAt(), 0));
        legacy(legacy, ANA, new Account(new Identity("account-2", new Username("Bob")), HASH));
        var database = PlayersDatabase.open(target, legacy);
        var accounts = new SqliteAccountRepository(database);
        assertEquals(ANA, accounts.findByUsername(new Username("Ana")).orElseThrow());
        assertEquals(previous, profiles.findByName(new PlayerName("Ana")).orElseThrow());
        var bob = profiles.findByName(new PlayerName("Bob")).orElseThrow();
        assertEquals(1000, bob.elo());
        assertEquals(0, profiles.findById("unclaimed").orElseThrow().elo());
        assertTrue(new LoginUseCase(accounts, new Argon2PasswordVerifier()).execute(new LoginUseCase.Input("Ana", PASSWORD)).succeeded());
        PlayersDatabase.open(target, legacy);
        assertEquals(bob, profiles.findByName(new PlayerName("Bob")).orElseThrow());
        assertTrue(Files.exists(directory.resolve("players.db.before-merge")));
        assertTrue(Files.exists(directory.resolve("authentication.db.before-merge")));
        assertEquals(2, count(legacy, "accounts"));
        assertEquals(2, count(target, "accounts"));
        assertEquals(2, count(directory.resolve("players.db.before-merge"), "players"));
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + target);
             var statement = connection.createStatement(); var rows = statement.executeQuery("PRAGMA foreign_key_check")) {
            assertFalse(rows.next());
        }
    }

    @Test
    void conflictingAccountsRollbackTheWholeImportWithoutOverwritingAnything() throws Exception {
        Path target = directory.resolve("players.db"), legacy = directory.resolve("authentication.db");
        var database = SqliteDatabase.open(target);
        new SqliteRegistrationRepository(database).register(ANA, new Player("player-1", new PlayerName("Ana")));
        var bob = new Account(new Identity("account-2", new Username("Bob")), HASH);
        var conflict = new Account(new Identity("other-account-id", new Username("Ana")), "different-hash");
        legacy(legacy, bob, conflict);
        assertThrows(IllegalStateException.class, () -> PlayersDatabase.open(target, legacy));
        assertEquals(1, count(target, "accounts"));
        assertEquals(1, count(target, "players"));
        assertEquals(ANA, new SqliteAccountRepository(database).findByUsername(new Username("Ana")).orElseThrow());
        assertEquals(2, count(legacy, "accounts"));
    }

    private void legacy(Path path, Account... accounts) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + path);
             var schema = connection.createStatement()) {
            schema.execute("CREATE TABLE accounts (id TEXT PRIMARY KEY, username TEXT UNIQUE, password_hash TEXT NOT NULL)");
            try (var statement = connection.prepareStatement("INSERT INTO accounts VALUES (?, ?, ?)")) {
                for (var account : accounts) {
                    statement.setString(1, account.identity().id());
                    statement.setString(2, account.identity().username().value());
                    statement.setString(3, account.passwordHash());
                    statement.executeUpdate();
                }
            }
        }
    }

    private int count(Path path, String table) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + path);
             var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT count(*) FROM " + table)) {
            rows.next();
            return rows.getInt(1);
        }
    }
}
