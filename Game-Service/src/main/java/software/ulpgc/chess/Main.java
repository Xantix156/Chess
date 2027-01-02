package software.ulpgc.chess;

import java.nio.file.Path;
import software.ulpgc.chess.architecture.application.ports.GameRepository;
import software.ulpgc.chess.architecture.application.ports.PositionDeserializer;
import software.ulpgc.chess.architecture.application.usecases.CheckMoveUseCase;
import software.ulpgc.chess.architecture.application.usecases.ApplyGameActionUseCase;
import software.ulpgc.chess.infrastructure.adapters.persistence.GamePersistence;
import software.ulpgc.chess.architecture.application.usecases.CreateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.MakeMoveUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetLegalMovesUseCase;
import software.ulpgc.chess.architecture.application.usecases.EvaluateGameUseCase;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.infrastructure.adapters.FenBoardDeserializer;
import software.ulpgc.chess.infrastructure.adapters.FenPositionDeserializer;
import software.ulpgc.chess.infrastructure.adapters.FenStateDeserializer;
import software.ulpgc.chess.infrastructure.adapters.GameHttpServer;
import software.ulpgc.chess.infrastructure.adapters.InMemoryGameRepository;
import software.ulpgc.chess.infrastructure.adapters.UuidGameIdGenerator;

public class Main {
    public static void main(String[] args) {
        var deserializer = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
        start(server(repository(deserializer), deserializer));
    }

    private static GameRepository repository(PositionDeserializer deserializer) {
        String storage = System.getenv().getOrDefault("GAME_STORAGE", "files");
        return switch (storage) {
            case "memory" -> new InMemoryGameRepository();
            case "files" -> GamePersistence.open(
                    Path.of(System.getenv().getOrDefault("GAME_DATA_DIR", "data/games")), deserializer);
            default -> throw new IllegalArgumentException("GAME_STORAGE must be files or memory");
        };
    }

    private static GameHttpServer server(GameRepository repository, PositionDeserializer deserializer) {
        var createGame = new CreateGameUseCase(repository, deserializer, new UuidGameIdGenerator());
        var getGame = new GetGameUseCase(repository);
        var rules = new MoveRules();
        var makeMove = new MakeMoveUseCase(repository, rules);
        var getLegalMoves = new GetLegalMovesUseCase(repository, rules);
        var evaluateGame = new EvaluateGameUseCase(rules);
        var checkMove = new CheckMoveUseCase(repository, rules);
        return new GameHttpServer(createGame, getGame, makeMove, getLegalMoves, evaluateGame, checkMove, new ApplyGameActionUseCase(repository, rules));
    }

    private static void start(GameHttpServer server) {
        String host = System.getenv().getOrDefault("GAME_SERVICE_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("GAME_SERVICE_PORT", "7070"));
        server.start(host, port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
    }
}
