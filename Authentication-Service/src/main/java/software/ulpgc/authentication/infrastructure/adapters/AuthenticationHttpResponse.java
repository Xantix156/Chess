package software.ulpgc.authentication.infrastructure.adapters;

import io.javalin.http.Context;
import software.ulpgc.authentication.architecture.application.model.AuthenticationError;
import software.ulpgc.authentication.architecture.application.model.AuthenticationResult;

final class AuthenticationHttpResponse {
    private final AuthenticationJson json;

    AuthenticationHttpResponse(AuthenticationJson json) {
        this.json = json;
    }

    void authentication(Context context, AuthenticationResult result) {
        if (result.succeeded()) send(context, 200, json.identity(result.identity()));
        else failure(context, result.error());
    }

    void failure(Context context, AuthenticationError error) {
        int status = switch (error) {
            case INVALID_INPUT -> 400;
            case INVALID_CREDENTIALS -> 401;
        };
        String message = switch (error) {
            case INVALID_INPUT -> "Se requiere un nombre válido y una contraseña no vacia";
            case INVALID_CREDENTIALS -> "Usuario o contraseña incorrectos";
        };
        error(context, status, error.name(), message);
    }

    void httpFailure(Context context, int status) {
        if (status == 429) context.header("Retry-After", "60");
        String code = switch (status) {
            case 404 -> "NOT_FOUND";
            case 405 -> "METHOD_NOT_ALLOWED";
            case 413 -> "REQUEST_TOO_LARGE";
            case 429 -> "TOO_MANY_REQUESTS";
            default -> "HTTP_ERROR";
        };
        error(context, status, code, "No se pudo procesar la petición");
    }

    void error(Context context, int status, String code, String message) {
        send(context, status, json.error(code, message));
    }

    private void send(Context context, int status, String body) {
        context.status(status).contentType("application/json; charset=utf-8").result(body);
    }
}
