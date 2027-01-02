package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.*;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.usecases.*;

final class GameActionHttpRoutes {
    private final ApplyGameActionUseCase actions;
    private final GameHttpResponse response;

    GameActionHttpRoutes(ApplyGameActionUseCase actions, GameJson json, EvaluateGameUseCase evaluate) {
        this.actions = actions; response = new GameHttpResponse(json, evaluate);
    }

    void configure(JavalinConfig config) {
        for (String prefix : new String[]{"", "/api"}) config.routes.post(prefix + "/games/{id}/actions", this::apply);
    }

    private void apply(Context context) {
        if (!context.isJson()) { response.error(context, 415, "UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json"); return; }
        ApplyGameActionUseCase.Input input;
        try {
            var body = JsonParser.parseString(context.body()).getAsJsonObject();
            input = new ApplyGameActionUseCase.Input(context.pathParam("id"), Color.valueOf(text(body, "actor")), GameAction.valueOf(text(body, "action")));
        } catch (JsonParseException | IllegalArgumentException | IllegalStateException exception) {
            response.failure(context, GameError.INVALID_ACTION); return;
        }
        response.game(context, actions.execute(input));
    }

    private String text(JsonObject body, String key) {
        var value = body.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new IllegalArgumentException();
        return value.getAsString();
    }
}
