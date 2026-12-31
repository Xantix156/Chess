package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import software.ulpgc.players.architecture.application.Operation;
import software.ulpgc.players.architecture.application.model.PlayerResult;
import software.ulpgc.players.architecture.application.usecases.UpdatePlayerUseCase;

public class PlayerHttpServer implements AutoCloseable {
    private final Javalin application;

    public PlayerHttpServer(Operation<String, PlayerResult> create, Operation<String, PlayerResult> get,
                            Operation<UpdatePlayerUseCase.Input, PlayerResult> update,
                            Operation<String, PlayerResult> findByName) {
        var gson = new GsonBuilder().serializeNulls().setStrictness(Strictness.STRICT).create();
        var controller = new PlayerHttpController(create, get, update, findByName, new PlayerJson(gson));
        application = Javalin.create(config -> configure(config, controller));
    }

    private static void configure(JavalinConfig config, PlayerHttpController controller) {
        routes(config, controller, "");
        routes(config, controller, "/api");
        config.routes.exception(Exception.class, (exception, context) -> {
            System.getLogger(PlayerHttpServer.class.getName()).log(System.Logger.Level.ERROR,
                    "Unexpected players HTTP error", exception);
            controller.internalError(context);
        });
    }

    private static void routes(JavalinConfig config, PlayerHttpController controller, String prefix) {
        config.routes.post(prefix + "/players", controller::create);
        config.routes.get(prefix + "/players", controller::findByName);
        config.routes.get(prefix + "/players/{id}", controller::get);
        config.routes.put(prefix + "/players/{id}", controller::update);
    }

    public PlayerHttpServer start(String host, int port) {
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
