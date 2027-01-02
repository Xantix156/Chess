package software.ulpgc.players.infrastructure.adapters;

import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import java.util.List;

final class AccountCors {
    private final List<String> origins;

    AccountCors(List<String> origins) { this.origins = List.copyOf(origins); }

    void configure(JavalinConfig config) {
        config.routes.before(context -> {
            if (allowed(context)) context.header("Access-Control-Allow-Origin", context.header("Origin")).header("Vary", "Origin");
        });
    }

    void preflight(Context context) {
        if (!allowed(context)) { context.status(403); return; }
        context.header("Access-Control-Allow-Methods", "POST, OPTIONS")
                .header("Access-Control-Allow-Headers", "Content-Type, Accept").status(204);
    }

    private boolean allowed(Context context) {
        String origin = context.header("Origin");
        return origin != null && origins.contains(origin);
    }
}
