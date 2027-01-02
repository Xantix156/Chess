package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.*;
import io.javalin.config.JavalinConfig;
import io.javalin.http.*;
import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.usecases.ApplyMatchActionUseCase;
import java.util.Map;

final class MatchActionHttpRoutes {
    private final ApplyMatchActionUseCase actions;
    private final Gson gson = new GsonBuilder().setStrictness(Strictness.STRICT).create();

    MatchActionHttpRoutes(ApplyMatchActionUseCase actions) { this.actions = actions; }

    void configure(JavalinConfig config, Handler preflight) {
        for (String prefix : new String[]{"", "/api"}) {
            config.routes.post(prefix + "/matches/{id}/actions", this::apply);
            config.routes.options(prefix + "/matches/{id}/actions", preflight);
        }
    }

    private void apply(Context context) {
        if (!context.isJson()) { failure(context, 415, "UNSUPPORTED_MEDIA_TYPE"); return; }
        ApplyMatchActionUseCase.Input input;
        try {
            var body = gson.fromJson(context.body(), JsonObject.class);
            if (body == null) throw new IllegalArgumentException();
            input = new ApplyMatchActionUseCase.Input(context.pathParam("id"), text(body, "playerId"), MatchAction.valueOf(text(body, "action")));
        } catch (JsonParseException | IllegalArgumentException exception) { failure(context, 400, "INVALID_INPUT"); return; }
        var result = actions.execute(input);
        if (result.error() == null) context.contentType("application/json").result("{\"accepted\":true}");
        else failure(context, switch (result.error()) {
            case INVALID_INPUT, INVALID_ACTION -> 400; case MATCH_NOT_FOUND -> 404; case NOT_PARTICIPANT -> 403; default -> 409;
        }, result.error().name());
    }

    private String text(JsonObject body, String key) {
        var value = body.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
        return value.getAsString();
    }

    private void failure(Context context, int status, String code) {
        context.status(status).contentType("application/json").result(gson.toJson(Map.of("error", code, "message", "No se pudo completar la acción.")));
    }
}
