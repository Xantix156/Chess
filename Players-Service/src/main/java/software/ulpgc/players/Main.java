package software.ulpgc.players;

import software.ulpgc.players.architecture.application.ports.PlayerRepository;
import software.ulpgc.players.architecture.application.usecases.*;
import software.ulpgc.players.infrastructure.adapters.PlayerHttpServer;
import software.ulpgc.players.infrastructure.adapters.UuidPlayerIdGenerator;
import software.ulpgc.players.infrastructure.adapters.persistence.SqlitePlayerRepository;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        start(server(SqlitePlayerRepository.open(databasePath())));
    }

    private static Path databasePath() {
        String configured = System.getenv("PLAYERS_DB_PATH");
        if (configured != null && !configured.isBlank()) return Path.of(configured);
        Path root = Path.of("").toAbsolutePath();
        if (root.getFileName().toString().equals("Players-Service")) root = root.getParent();
        return root.resolve("db/sqlite/players.db");
    }

    private static PlayerHttpServer server(PlayerRepository repository) {
        return new PlayerHttpServer(new CreatePlayerUseCase(repository, new UuidPlayerIdGenerator()),
                new GetPlayerUseCase(repository), new UpdatePlayerUseCase(repository), new FindPlayerByNameUseCase(repository));
    }

    private static void start(PlayerHttpServer server) {
        String host = System.getenv().getOrDefault("PLAYERS_SERVICE_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("PLAYERS_SERVICE_PORT", "7071"));
        server.start(host, port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
    }
}
