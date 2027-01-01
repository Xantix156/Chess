package software.ulpgc.authentication.infrastructure.adapters;

import java.nio.file.Path;
import java.util.Map;

public record AuthenticationConfiguration(String host, int port, Path database) {
    public AuthenticationConfiguration {
        database = database.toAbsolutePath().normalize();
    }

    public static AuthenticationConfiguration load() {
        return from(System.getenv(), Path.of("").toAbsolutePath());
    }

    public static AuthenticationConfiguration from(Map<String, String> environment, Path workingDirectory) {
        String host = value(environment, "AUTHENTICATION_SERVICE_HOST", "127.0.0.1");
        int port = Integer.parseInt(value(environment, "AUTHENTICATION_SERVICE_PORT", "7072"));
        return new AuthenticationConfiguration(host, port, databasePath(environment, workingDirectory));
    }

    private static Path databasePath(Map<String, String> environment, Path workingDirectory) {
        Path root = workingDirectory.toAbsolutePath().normalize();
        String configured = environment.get("AUTHENTICATION_DB_PATH");
        if (configured != null && !configured.isBlank()) return root.resolve(configured);
        if (root.getFileName() != null && root.getFileName().toString().equals("Authentication-Service")) root = root.getParent();
        return root.resolve("db/sqlite/authentication.db");
    }

    private static String value(Map<String, String> environment, String name, String fallback) {
        String value = environment.get(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
