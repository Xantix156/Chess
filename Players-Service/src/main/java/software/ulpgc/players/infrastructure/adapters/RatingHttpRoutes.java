package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.*;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import software.ulpgc.players.architecture.application.usecases.AwardRatingUseCase;
import java.util.Map;

public final class RatingHttpRoutes {
    private final AwardRatingUseCase award;
    private final Gson gson = new GsonBuilder().setStrictness(Strictness.STRICT).create();

    public RatingHttpRoutes(AwardRatingUseCase award) { this.award = award; }

    void configure(JavalinConfig config) {
        for (String prefix : new String[]{"", "/api"}) config.routes.post(prefix + "/rating-results", this::apply);
    }

    private void apply(Context context) {
        if (context.contentType() == null || !context.contentType().split(";", 2)[0].trim().equalsIgnoreCase("application/json")) {
            failure(context, 415, "UNSUPPORTED_MEDIA_TYPE"); return;
        }
        try {
            var body = gson.fromJson(context.body(), JsonObject.class);
            if (body == null) throw new JsonParseException("Expected an object");
            var result = award.execute(new AwardRatingUseCase.Input(text(body, "matchId"), text(body, "winnerId"), text(body, "loserId")));
            if (result.error() == null) context.contentType("application/json").result(gson.toJson(result.award()));
            else failure(context, switch (result.error()) { case INVALID_INPUT -> 400; case PLAYER_NOT_FOUND -> 404; case RESULT_CONFLICT -> 409; }, result.error().name());
        } catch (JsonParseException exception) { failure(context, 400, "INVALID_REQUEST"); }
    }

    private String text(JsonObject body, String key) {
        var value = body.get(key);
        if (value == null || value.isJsonNull()) return null;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) throw new JsonParseException("Expected text");
        return value.getAsString();
    }

    private void failure(Context context, int status, String code) {
        context.status(status).contentType("application/json").result(gson.toJson(Map.of("error", code, "message", "No se pudo actualizar el elo.")));
    }
}
