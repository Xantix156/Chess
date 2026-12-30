package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.JsonParseException;
import io.javalin.http.Context;
import software.ulpgc.chess.architecture.application.model.GameError;
import java.util.function.Consumer;
import java.util.function.Function;

final class GameHttpRequest {
    private final GameJson json;
    private final GameHttpResponse response;

    GameHttpRequest(GameJson json, GameHttpResponse response) {
        this.json = json;
        this.response = response;
    }

    <T> void json(Context context, Function<JavalinContextInput, T> parse, Consumer<T> action) {
        if (context.isJson()) read(context, parse, action);
        else response.error(context, 415, "UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json");
    }

    <T> void read(Context context, Function<JavalinContextInput, T> parse, Consumer<T> action) {
        T input;
        try {
            input = parse.apply(new JavalinContextInput(context, json));
        } catch (JsonParseException exception) {
            response.error(context, 400, "INVALID_REQUEST", "El cuerpo debe ser un objeto JSON valido");
            return;
        } catch (IllegalArgumentException exception) {
            response.failure(context, GameError.INVALID_MOVE);
            return;
        }
        action.accept(input);
    }
}
