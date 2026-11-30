package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import io.javalin.Javalin;
import software.ulpgc.chess.architecture.application.usecases.CreateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.UpdateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.MakeMoveUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetLegalMovesUseCase;
import software.ulpgc.chess.architecture.application.usecases.EvaluateGameUseCase;

public class GameHttpServer implements AutoCloseable {
    private final Javalin application;

    public GameHttpServer(CreateGameUseCase createGame, GetGameUseCase getGame, UpdateGameUseCase updateGame,
                          MakeMoveUseCase makeMove, GetLegalMovesUseCase getLegalMoves, EvaluateGameUseCase evaluateGame) {
        GameJson json = new GameJson(new GsonBuilder().serializeNulls().setStrictness(Strictness.STRICT).create());
        GameHttpController controller = new GameHttpController(createGame, getGame, updateGame, makeMove, getLegalMoves, evaluateGame, json);
        application = Javalin.create(config -> {
            config.routes.post("/games", controller::create);
            config.routes.get("/games/{id}", controller::get);
            config.routes.put("/games/{id}", controller::update);
            config.routes.post("/games/{id}/moves", controller::move);
            config.routes.get("/games/{id}/moves", controller::legalMoves);
            config.routes.exception(Exception.class, (exception, context) -> {
                System.getLogger(GameHttpServer.class.getName()).log(System.Logger.Level.ERROR,
                        "Unexpected HTTP error", exception);
                controller.internalError(context);
            });
        });
    }

    public GameHttpServer start(String host, int port) {
        application.start(host, port);
        return this;
    }

    public int port() {
        return application.port();
    }

    @Override
    public void close() {
        application.stop();
    }
}
