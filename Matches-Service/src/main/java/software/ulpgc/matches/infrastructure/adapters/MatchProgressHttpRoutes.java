package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.Gson;
import io.javalin.config.JavalinConfig;
import io.javalin.http.*;
import software.ulpgc.matches.architecture.application.usecases.*;
import java.util.Map;

public final class MatchProgressHttpRoutes {
    private final GetMatchParticipantsUseCase participants;
    private final CompleteMatchUseCase complete;
    private final Gson gson = new Gson();
    private final ApplyMatchActionUseCase actions;

    public MatchProgressHttpRoutes(GetMatchParticipantsUseCase participants, CompleteMatchUseCase complete) {
        this(participants, complete, null);
    }

    public MatchProgressHttpRoutes(GetMatchParticipantsUseCase participants, CompleteMatchUseCase complete, ApplyMatchActionUseCase actions) {
        this.participants = participants; this.complete = complete;
        this.actions = actions;
    }

    void configure(JavalinConfig config, Handler preflight) {
        if (actions != null) new MatchActionHttpRoutes(actions).configure(config, preflight);
        for (String prefix : new String[]{"", "/api"}) {
            config.routes.get(prefix + "/matches/{id}/players", this::players);
            config.routes.post(prefix + "/matches/{id}/result", this::finish);
            config.routes.options(prefix + "/matches/{id}/result", preflight);
        }
    }

    private void players(Context context) {
        var result = participants.execute(context.pathParam("id"));
        if (result.error() != null) missing(context);
        else send(context, result.participants());
    }

    private void finish(Context context) {
        var result = complete.execute(context.pathParam("id"));
        if (result.error() != null) missing(context);
        else send(context, result.completion());
    }

    private void missing(Context context) {
        context.status(404); send(context, Map.of("error", "MATCH_NOT_FOUND", "message", "El encuentro no existe."));
    }

    private void send(Context context, Object value) { context.contentType("application/json").result(gson.toJson(value)); }
}
