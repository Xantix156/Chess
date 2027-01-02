package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.http.staticfiles.Location;
import software.ulpgc.chess.architecture.application.usecases.CreateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.MakeMoveUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetLegalMovesUseCase;
import software.ulpgc.chess.architecture.application.usecases.EvaluateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.CheckMoveUseCase;
import software.ulpgc.chess.architecture.application.usecases.ApplyGameActionUseCase;

public class GameHttpServer implements AutoCloseable {
    private final Javalin application;

    public GameHttpServer(CreateGameUseCase createGame, GetGameUseCase getGame,
                          MakeMoveUseCase makeMove, GetLegalMovesUseCase getLegalMoves, EvaluateGameUseCase evaluateGame,
                          CheckMoveUseCase checkMove) {
        this(createGame, getGame, makeMove, getLegalMoves, evaluateGame, checkMove, null);
    }

    public GameHttpServer(CreateGameUseCase createGame, GetGameUseCase getGame,
                          MakeMoveUseCase makeMove, GetLegalMovesUseCase getLegalMoves, EvaluateGameUseCase evaluateGame,
                          CheckMoveUseCase checkMove, ApplyGameActionUseCase actions) {
        GameJson json = new GameJson(new GsonBuilder().serializeNulls().setStrictness(Strictness.STRICT).create());
        GameHttpController controller = new GameHttpController(createGame, getGame, makeMove, getLegalMoves,
                evaluateGame, checkMove, json);
        application = Javalin.create(config -> {
            configure(config, controller);
            if (actions != null) new GameActionHttpRoutes(actions, json, evaluateGame).configure(config);
        });
    }

    private static void configure(JavalinConfig config, GameHttpController controller) {
        frontend(config);
        routes(config, controller, "");
        routes(config, controller, "/api");
        errors(config, controller);
    }

    private static void frontend(JavalinConfig config) {
        config.staticFiles.add(files -> {
            files.hostedPath = "/";
            files.directory = "/web";
            files.location = Location.CLASSPATH;
            files.headers = java.util.Map.of("Cache-Control", "no-store");
        });
    }

    private static void errors(JavalinConfig config, GameHttpController controller) {
        config.routes.exception(Exception.class, (exception, context) -> {
            System.getLogger(GameHttpServer.class.getName()).log(System.Logger.Level.ERROR,
                    "Unexpected HTTP error", exception);
            controller.internalError(context);
        });
    }

    private static void routes(JavalinConfig config, GameHttpController controller, String prefix) {
        config.routes.post(prefix + "/games", controller::create);
        config.routes.get(prefix + "/games/{id}", controller::get);
        config.routes.post(prefix + "/games/{id}/moves", controller::move);
        config.routes.get(prefix + "/games/{id}/moves", controller::legalMoves);
        config.routes.get(prefix + "/games/{id}/history", controller::history);
        config.routes.post(prefix + "/games/{id}/moves/check", controller::checkMove);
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
