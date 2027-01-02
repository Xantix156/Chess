package software.ulpgc.matches.infrastructure.adapters;

import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import software.ulpgc.matches.architecture.application.usecases.*;
import java.util.List;

public final class MatchmakingHttpRoutes {
    private final MatchmakingHttpController controller;
    private final List<String> origins;
    private final MatchProgressHttpRoutes progress;

    public MatchmakingHttpRoutes(FindMatchUseCase find, CancelMatchSearchUseCase cancel, List<String> origins) {
        this(find, cancel, origins, null);
    }

    public MatchmakingHttpRoutes(FindMatchUseCase find, CancelMatchSearchUseCase cancel, List<String> origins, MatchProgressHttpRoutes progress) {
        controller = new MatchmakingHttpController(find, cancel);
        this.origins = List.copyOf(origins);
        this.progress = progress;
    }

    void configure(JavalinConfig config) {
        config.routes.before(context -> {
            if (allowed(context)) context.header("Access-Control-Allow-Origin", context.header("Origin")).header("Vary", "Origin");
        });
        for (String prefix : new String[]{"", "/api"}) {
            config.routes.post(prefix + "/matchmaking/search", controller::search);
            config.routes.delete(prefix + "/matchmaking/{requestId}", controller::cancel);
            config.routes.options(prefix + "/matchmaking/search", this::preflight);
            config.routes.options(prefix + "/matchmaking/{requestId}", this::preflight);
        }
        config.routes.exception(ServiceUnavailableException.class, (exception, context) -> controller.unavailable(context));
        if (progress != null) progress.configure(config, this::preflight);
    }

    private void preflight(Context context) {
        if (!allowed(context)) { context.status(403); return; }
        context.header("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS")
                .header("Access-Control-Allow-Headers", "Accept, Content-Type").status(204);
    }

    private boolean allowed(Context context) { return context.header("Origin") != null && origins.contains(context.header("Origin")); }
}
