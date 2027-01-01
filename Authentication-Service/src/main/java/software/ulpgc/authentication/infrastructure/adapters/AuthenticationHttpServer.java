package software.ulpgc.authentication.infrastructure.adapters;

import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.http.HttpResponseException;
import io.javalin.plugin.bundled.RateLimitPlugin;
import software.ulpgc.authentication.architecture.application.Operation;
import software.ulpgc.authentication.architecture.application.model.AuthenticationResult;
import software.ulpgc.authentication.architecture.application.usecases.LoginUseCase;

public final class AuthenticationHttpServer implements AutoCloseable {
    private final Javalin application;

    public AuthenticationHttpServer(Operation<LoginUseCase.Input, AuthenticationResult> login) {
        var gson = new GsonBuilder().setStrictness(Strictness.STRICT).create();
        var controller = new AuthenticationHttpController(login, new AuthenticationJson(gson));
        application = Javalin.create(config -> configure(config, controller));
    }

    private static void configure(JavalinConfig config, AuthenticationHttpController controller) {
        config.http.maxRequestSize = 8192;
        config.http.prefer405over404 = true;
        config.registerPlugin(new RateLimitPlugin(rate -> rate.setKeyFunction(context -> context.req().getRemoteAddr())));
        config.routes.before(context -> context.header("Cache-Control", "no-store").header("X-Content-Type-Options", "nosniff"));
        config.routes.post("/auth/login", controller::login);
        config.routes.post("/api/auth/login", controller::login);
        config.routes.exception(HttpResponseException.class, (exception, context) -> controller.httpFailure(context, exception.getStatus()));
        config.routes.error(404, context -> controller.httpFailure(context, 404));
        config.routes.error(405, context -> controller.httpFailure(context, 405));
    }

    public AuthenticationHttpServer start(String host, int port) {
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
