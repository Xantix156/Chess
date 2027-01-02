package software.ulpgc.players.infrastructure.adapters;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public record PlayersConfiguration(String host, int port, Path database, Path legacyAccounts, List<String> origins) {
    private static final String ORIGINS = "http://127.0.0.1:7070,http://localhost:7070,http://127.0.0.1:5173,http://localhost:5173";

    public static PlayersConfiguration load() { return from(System.getenv(), Path.of("").toAbsolutePath()); }

    public static PlayersConfiguration from(Map<String, String> environment, Path workingDirectory) {
        Path root = workingDirectory.getFileName().toString().equals("Players-Service") ? workingDirectory.getParent() : workingDirectory;
        Path database = Path.of(value(environment, "PLAYERS_DB_PATH", root.resolve("db/sqlite/players.db").toString()));
        return new PlayersConfiguration(value(environment, "PLAYERS_SERVICE_HOST", "127.0.0.1"),
                Integer.parseInt(value(environment, "PLAYERS_SERVICE_PORT", "7071")), database,
                Path.of(value(environment, "PLAYERS_LEGACY_AUTHENTICATION_DB_PATH", database.resolveSibling("authentication.db").toString())),
                Arrays.stream(value(environment, "PLAYERS_CORS_ORIGINS", ORIGINS).split(",")).map(String::strip).toList());
    }

    private static String value(Map<String, String> environment, String name, String fallback) {
        String value = environment.get(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
