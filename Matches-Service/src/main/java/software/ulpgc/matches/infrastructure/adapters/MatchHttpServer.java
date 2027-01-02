package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.http.HttpResponseException;
import software.ulpgc.matches.architecture.application.usecases.CreateMatchUseCase;
import software.ulpgc.matches.architecture.application.usecases.GetMatchUseCase;

public final class MatchHttpServer implements AutoCloseable {
    private final Javalin application;

    public MatchHttpServer(CreateMatchUseCase create, GetMatchUseCase get) {
        this(create, get, null);
    }

    public MatchHttpServer(CreateMatchUseCase create, GetMatchUseCase get, MatchmakingHttpRoutes matchmaking) {
        this(create, get, matchmaking, null);
    }

    public MatchHttpServer(CreateMatchUseCase create, GetMatchUseCase get, MatchmakingHttpRoutes matchmaking, MatchArchiveHttpRoutes archive) {
        var json = new MatchJson(new GsonBuilder().setStrictness(Strictness.STRICT).create());
        var controller = new MatchHttpController(create, get, json);
        application = Javalin.create(config -> {
            if (archive != null) archive.configure(config);
            configure(config, controller);
            if (matchmaking != null) matchmaking.configure(config);
        });
    }

    private static void configure(JavalinConfig config, MatchHttpController controller) {
        config.http.maxRequestSize = 8192;
        config.http.prefer405over404 = true;
        config.routes.before(context -> context.header("Cache-Control", "no-store"));
        for (String prefix : new String[]{"", "/api"}) {
            config.routes.post(prefix + "/matches", controller::create);
            config.routes.get(prefix + "/matches/{id}", controller::get);
        }
        config.routes.exception(HttpResponseException.class, (exception, context) -> controller.httpFailure(context, exception.getStatus()));
        config.routes.error(404, context -> { if (context.result() == null) controller.httpFailure(context, 404); });
        config.routes.error(405, context -> { if (context.result() == null) controller.httpFailure(context, 405); });
    }

    public MatchHttpServer start(String host, int port) {
        application.start(host, port);
        return this;
    }

    public int port() { return application.port(); }

    @Override
    public void close() { application.stop(); }
}
