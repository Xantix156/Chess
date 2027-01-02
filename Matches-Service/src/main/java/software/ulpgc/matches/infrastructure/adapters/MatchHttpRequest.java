package software.ulpgc.matches.infrastructure.adapters;

import com.google.gson.JsonParseException;
import io.javalin.http.Context;
import software.ulpgc.matches.architecture.application.usecases.CreateMatchUseCase;
import java.util.function.Consumer;

final class MatchHttpRequest {
    private final MatchJson json;
    private final MatchHttpResponse response;

    MatchHttpRequest(MatchJson json, MatchHttpResponse response) {
        this.json = json;
        this.response = response;
    }

    void input(Context context, Consumer<CreateMatchUseCase.Input> action) {
        if (!context.isJson()) {
            response.error(context, 415, "UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json");
            return;
        }
        CreateMatchUseCase.Input input;
        try {
            input = json.input(context.body());
        } catch (JsonParseException exception) {
            response.error(context, 400, "INVALID_REQUEST", "Se requiere un objeto JSON con gameId, whitePlayerId y blackPlayerId de tipo texto");
            return;
        }
        action.accept(input);
    }
}
