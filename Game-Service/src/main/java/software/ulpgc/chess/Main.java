package software.ulpgc.chess;

import software.ulpgc.chess.architecture.application.usecases.CreateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.UpdateGameUseCase;
import software.ulpgc.chess.infrastructure.adapters.FenBoardDeserializer;
import software.ulpgc.chess.infrastructure.adapters.FenPositionDeserializer;
import software.ulpgc.chess.infrastructure.adapters.FenStateDeserializer;
import software.ulpgc.chess.infrastructure.adapters.GameHttpServer;
import software.ulpgc.chess.infrastructure.adapters.InMemoryGameRepository;
import software.ulpgc.chess.infrastructure.adapters.UuidGameIdGenerator;

public class Main {
    public static void main(String[] args) {
        var repository = new InMemoryGameRepository();
        var deserializer = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
        var createGame = new CreateGameUseCase(repository, deserializer, new UuidGameIdGenerator());
        var getGame = new GetGameUseCase(repository);
        var updateGame = new UpdateGameUseCase(repository, deserializer);
        var server = new GameHttpServer(createGame, getGame, updateGame);
        String host = System.getenv().getOrDefault("GAME_SERVICE_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("GAME_SERVICE_PORT", "7070"));
        server.start(host, port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
    }
}
