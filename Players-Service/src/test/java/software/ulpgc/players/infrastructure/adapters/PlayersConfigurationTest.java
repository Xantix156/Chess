package software.ulpgc.players.infrastructure.adapters;

import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class PlayersConfigurationTest {
    @Test
    void rootAndModuleExecutionsResolveTheSameDatabase() {
        Path root = Path.of("project").toAbsolutePath();
        var configuration = PlayersConfiguration.from(Map.of(), root);
        assertEquals(configuration, PlayersConfiguration.from(Map.of(), root.resolve("Players-Service")));
        assertEquals(root.resolve("db/sqlite/players.db"), configuration.database());
        assertEquals(root.resolve("db/sqlite/authentication.db"), configuration.legacyAccounts());
        assertEquals(7071, configuration.port());
        assertTrue(configuration.origins().contains("http://127.0.0.1:7070"));
    }

    @Test
    void databaseAndPublicOriginsCanBeConfiguredIndependently() {
        var configuration = PlayersConfiguration.from(Map.of("PLAYERS_DB_PATH", "data/players.db",
                "PLAYERS_SERVICE_HOST", "0.0.0.0", "PLAYERS_SERVICE_PORT", "8080",
                "PLAYERS_CORS_ORIGINS", "https://chess.example, https://preview.example"), Path.of("project").toAbsolutePath());
        assertEquals(Path.of("data/players.db"), configuration.database());
        assertEquals(Path.of("data/authentication.db"), configuration.legacyAccounts());
        assertEquals(2, configuration.origins().size());
        assertEquals("https://preview.example", configuration.origins().get(1));
        assertEquals(8080, configuration.port());
    }
}
