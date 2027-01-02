package software.ulpgc.players.infrastructure.adapters;

import com.google.gson.JsonParseException;
import io.javalin.http.Context;
import java.util.function.Consumer;
import java.util.function.Function;

final class AuthenticationHttpRequest {
    private final AuthenticationHttpResponse response;

    AuthenticationHttpRequest(AuthenticationHttpResponse response) {
        this.response = response;
    }

    <T> void credentials(Context context, Function<String, T> reader, Consumer<T> action) {
        if (!context.isJson()) {
            response.error(context, 415, "UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json");
            return;
        }
        T input;
        try {
            input = reader.apply(context.body());
        } catch (JsonParseException exception) {
            response.error(context, 400, "INVALID_REQUEST", "Se requiere un objeto JSON con username y password de tipo texto");
            return;
        }
        action.accept(input);
    }
}
