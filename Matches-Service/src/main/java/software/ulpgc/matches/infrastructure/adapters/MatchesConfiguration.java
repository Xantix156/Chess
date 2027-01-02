package software.ulpgc.matches.infrastructure.adapters;

import java.nio.file.Path;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public record MatchesConfiguration(String host, int port, Path database, URI games, URI players, List<String> origins) {
    public static MatchesConfiguration load() { return from(System.getenv(), Path.of("").toAbsolutePath()); }

    public static MatchesConfiguration from(Map<String, String> environment, Path workingDirectory) {
        Path root = workingDirectory.getFileName().toString().equals("Matches-Service") ? workingDirectory.getParent() : workingDirectory;
        return new MatchesConfiguration(value(environment, "MATCHES_SERVICE_HOST", "127.0.0.1"),
                Integer.parseInt(value(environment, "MATCHES_SERVICE_PORT", "7072")),
                Path.of(value(environment, "MATCHES_DB_PATH", root.resolve("db/sqlite/matches.db").toString())),
                URI.create(value(environment, "GAME_SERVICE_URL", "http://127.0.0.1:7070")),
                URI.create(value(environment, "PLAYERS_SERVICE_URL", "http://127.0.0.1:7071")),
                Arrays.stream(value(environment, "MATCHES_CORS_ORIGINS", "http://127.0.0.1:7070,http://localhost:7070,http://127.0.0.1:5173,http://localhost:5173").split(","))
                        .map(String::strip).toList());
    }

    private static String value(Map<String, String> environment, String name, String fallback) {
        String value = environment.get(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
