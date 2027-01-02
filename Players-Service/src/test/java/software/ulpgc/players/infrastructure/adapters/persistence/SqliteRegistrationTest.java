package software.ulpgc.players.infrastructure.adapters.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.players.architecture.application.model.*;
import java.nio.file.Path;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class SqliteRegistrationTest {
    @TempDir Path directory;

    @Test
    void accountInsertionFailureRollsBackTheProfileInsertion() throws Exception {
        Path path = directory.resolve("players.db");
        var database = SqliteDatabase.open(path);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + path);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER reject_account BEFORE INSERT ON accounts BEGIN SELECT RAISE(ABORT, 'test failure'); END");
        }
        var register = new SqliteRegistrationRepository(database);
        var account = new Account(new Identity("account-1", new Username("Ana")), "hash");
        assertThrows(IllegalStateException.class, () -> register.register(account, new Player("player-1", new PlayerName("Ana"))));
        assertTrue(new SqlitePlayerRepository(database).findById("player-1").isEmpty());
        assertTrue(new SqliteAccountRepository(database).findByUsername(new Username("Ana")).isEmpty());
    }

    @Test
    void renamingTheProfilePreservesTheAccountLinkAndLoginName() throws Exception {
        Path path = directory.resolve("players.db");
        var database = SqliteDatabase.open(path);
        var account = new Account(new Identity("account-1", new Username("Ana")), "hash");
        new SqliteRegistrationRepository(database).register(account, new Player("player-1", new PlayerName("Ana")));
        var players = new SqlitePlayerRepository(database);
        players.update("player-1", player -> player.withName(new PlayerName("Nombre visible")));
        assertEquals(account, new SqliteAccountRepository(database).findByUsername(new Username("Ana")).orElseThrow());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + path);
             var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT player_id FROM accounts WHERE id = 'account-1'")) {
            assertTrue(rows.next());
            assertEquals("player-1", rows.getString(1));
        }
    }
}
