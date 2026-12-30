package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.JsonParseException;
import io.javalin.http.Context;
import java.util.function.Consumer;

final class PlayerHttpRequest {
    private final PlayerJson json;
    private final PlayerHttpResponse response;

    PlayerHttpRequest(PlayerJson json, PlayerHttpResponse response) {
        this.json = json;
        this.response = response;
    }

    void name(Context context, Consumer<String> action) {
        if (!context.isJson()) {
            response.error(context, 415, "UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json");
            return;
        }
        String name;
        try {
            name = json.name(context.body());
        } catch (JsonParseException exception) {
            response.error(context, 400, "INVALID_REQUEST", "El cuerpo debe ser un objeto JSON con name de tipo texto");
            return;
        }
        action.accept(name);
    }
}
