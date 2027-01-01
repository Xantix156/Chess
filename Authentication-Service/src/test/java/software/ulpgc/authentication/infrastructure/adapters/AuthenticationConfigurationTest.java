package software.ulpgc.authentication.infrastructure.adapters;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class AuthenticationConfigurationTest {
    @TempDir Path directory;

    @Test
    void rootAndModuleWorkingDirectoriesResolveTheSameDefaultDatabase() {
        Path root = directory.resolve("Chess");
        var fromRoot = AuthenticationConfiguration.from(Map.of(), root);
        var fromModule = AuthenticationConfiguration.from(Map.of(), root.resolve("Authentication-Service"));
        assertEquals(fromRoot, fromModule);
        assertEquals(root.resolve("db/sqlite/authentication.db"), fromRoot.database());
        assertEquals("127.0.0.1", fromRoot.host());
        assertEquals(7072, fromRoot.port());
    }

    @Test
    void environmentOverridesHostPortAndDatabaseLocation() {
        var environment = Map.of("AUTHENTICATION_SERVICE_HOST", "0.0.0.0", "AUTHENTICATION_SERVICE_PORT", "8082",
                "AUTHENTICATION_DB_PATH", "data/accounts.db");
        var configuration = AuthenticationConfiguration.from(environment, directory);
        assertEquals("0.0.0.0", configuration.host());
        assertEquals(8082, configuration.port());
        assertEquals(directory.resolve("data/accounts.db"), configuration.database());
        Path absolute = directory.resolve("absolute.db");
        assertEquals(absolute, AuthenticationConfiguration.from(Map.of("AUTHENTICATION_DB_PATH", absolute.toString()), directory).database());
    }

    @Test
    void blankSettingsUseDefaultsAndPortZeroIsAvailableForTests() {
        var environment = Map.of("AUTHENTICATION_SERVICE_HOST", " ", "AUTHENTICATION_SERVICE_PORT", "",
                "AUTHENTICATION_DB_PATH", " ");
        assertEquals(AuthenticationConfiguration.from(Map.of(), directory), AuthenticationConfiguration.from(environment, directory));
        assertEquals(0, AuthenticationConfiguration.from(Map.of("AUTHENTICATION_SERVICE_PORT", "0"), directory).port());
    }

    @Test
    void nonNumericPortsFailDuringParsing() {
        assertThrows(NumberFormatException.class,
                () -> AuthenticationConfiguration.from(Map.of("AUTHENTICATION_SERVICE_PORT", "not-a-number"), directory));
    }
}
