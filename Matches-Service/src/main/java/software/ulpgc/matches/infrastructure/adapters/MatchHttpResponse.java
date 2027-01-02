package software.ulpgc.matches.infrastructure.adapters;

import io.javalin.http.Context;
import software.ulpgc.matches.architecture.application.model.MatchResult;

final class MatchHttpResponse {
    private final MatchJson json;

    MatchHttpResponse(MatchJson json) { this.json = json; }

    void match(Context context, MatchResult result, int status) {
        if (!result.succeeded()) {
            switch (result.error()) {
                case INVALID_INPUT -> error(context, 400, result.error().name(), "Se requiere una partida y dos jugadores distintos");
                case MATCH_NOT_FOUND -> error(context, 404, result.error().name(), "El encuentro no existe");
                case GAME_ALREADY_MATCHED -> error(context, 409, result.error().name(), "La partida ya pertenece a un encuentro");
            }
            return;
        }
        if (status == 201) {
            String prefix = context.path().startsWith("/api/") ? "/api" : "";
            context.header("Location", prefix + "/matches/" + result.match().id());
        }
        send(context, status, json.match(result.match()));
    }

    void httpFailure(Context context, int status) {
        String code = switch (status) {
            case 404 -> "NOT_FOUND";
            case 405 -> "METHOD_NOT_ALLOWED";
            case 413 -> "REQUEST_TOO_LARGE";
            default -> "HTTP_ERROR";
        };
        error(context, status, code, "No se pudo procesar la peticion");
    }

    void error(Context context, int status, String code, String message) {
        send(context, status, json.error(code, message));
    }

    private void send(Context context, int status, String body) {
        context.status(status).contentType("application/json; charset=utf-8").result(body);
    }
}
