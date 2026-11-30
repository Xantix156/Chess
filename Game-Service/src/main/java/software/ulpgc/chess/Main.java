package software.ulpgc.chess;

import software.ulpgc.chess.architecture.application.usecases.CreateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.UpdateGameUseCase;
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
        var repository = new InMemoryGameRepository();
        var deserializer = new FenPositionDeserializer(new FenBoardDeserializer(), new FenStateDeserializer());
        var createGame = new CreateGameUseCase(repository, deserializer, new UuidGameIdGenerator());
        var getGame = new GetGameUseCase(repository);
        var updateGame = new UpdateGameUseCase(repository, deserializer);
        var rules = new MoveRules();
        var makeMove = new MakeMoveUseCase(repository, rules);
        var getLegalMoves = new GetLegalMovesUseCase(repository, rules);
        var evaluateGame = new EvaluateGameUseCase(rules);
        var server = new GameHttpServer(createGame, getGame, updateGame, makeMove, getLegalMoves, evaluateGame);
        String host = System.getenv().getOrDefault("GAME_SERVICE_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("GAME_SERVICE_PORT", "7070"));
        server.start(host, port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
    }
}
