package software.ulpgc.authentication.infrastructure.adapters;

import com.google.gson.JsonParseException;
import io.javalin.http.Context;
import software.ulpgc.authentication.architecture.application.usecases.LoginUseCase;
import java.util.function.Consumer;

final class AuthenticationHttpRequest {
    private final AuthenticationJson json;
    private final AuthenticationHttpResponse response;

    AuthenticationHttpRequest(AuthenticationJson json, AuthenticationHttpResponse response) {
        this.json = json;
        this.response = response;
    }

    void credentials(Context context, Consumer<LoginUseCase.Input> action) {
        if (!context.isJson()) {
            response.error(context, 415, "UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json");
            return;
        }
        LoginUseCase.Input input;
        try {
            input = json.credentials(context.body());
        } catch (JsonParseException exception) {
            response.error(context, 400, "INVALID_REQUEST", "Se requiere un objeto JSON con username y password de tipo texto");
            return;
        }
        action.accept(input);
    }
}
