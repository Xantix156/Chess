package software.ulpgc.matches.infrastructure.adapters;

import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class MatchesConfigurationTest {
    @Test
    void rootAndModuleExecutionsUseTheSameDefaultDatabase() {
        Path root = Path.of("project").toAbsolutePath();
        var configuration = MatchesConfiguration.from(Map.of(), root);
        assertEquals(configuration, MatchesConfiguration.from(Map.of(), root.resolve("Matches-Service")));
        assertEquals(root.resolve("db/sqlite/matches.db"), configuration.database());
        assertEquals("127.0.0.1", configuration.host());
        assertEquals(7072, configuration.port());
    }

    @Test
    void deploymentCanConfigureHostPortAndDatabase() {
        var configuration = MatchesConfiguration.from(Map.of("MATCHES_SERVICE_HOST", "0.0.0.0",
                "MATCHES_SERVICE_PORT", "8080", "MATCHES_DB_PATH", "data/matches.db"), Path.of("project").toAbsolutePath());
        assertEquals("0.0.0.0", configuration.host());
        assertEquals(8080, configuration.port());
        assertEquals(Path.of("data/matches.db"), configuration.database());
    }

    @Test
    void blankEnvironmentValuesUseTheDefaults() {
        Path root = Path.of("project").toAbsolutePath();
        assertEquals(MatchesConfiguration.from(Map.of(), root), MatchesConfiguration.from(Map.of(
                "MATCHES_SERVICE_HOST", " ", "MATCHES_SERVICE_PORT", "", "MATCHES_DB_PATH", "\t"), root));
    }
}
