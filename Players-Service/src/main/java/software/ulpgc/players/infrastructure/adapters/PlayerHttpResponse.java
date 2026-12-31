package software.ulpgc.players.infrastructure.adapters;

import io.javalin.http.Context;
import software.ulpgc.players.architecture.application.model.PlayerError;
import software.ulpgc.players.architecture.application.model.PlayerResult;

final class PlayerHttpResponse {
    private final PlayerJson json;

    PlayerHttpResponse(PlayerJson json) {
        this.json = json;
    }

    void player(Context context, PlayerResult result, int status) {
        if (!result.succeeded()) {
            failure(context, result.error());
            return;
        }
        if (status == 201) location(context, result.player().id());
        send(context, status, json.player(result.player()));
    }

    void failure(Context context, PlayerError error) {
        int status = switch (error) {
            case INVALID_NAME -> 400;
            case NAME_ALREADY_EXISTS -> 409;
            case PLAYER_NOT_FOUND -> 404;
            case INTERNAL_ERROR -> 500;
        };
        error(context, status, error.name(), message(error));
    }

    void error(Context context, int status, String code, String message) {
        send(context, status, json.error(code, message));
    }

    private void location(Context context, String id) {
        String prefix = context.path().startsWith("/api/") ? "/api" : "";
        context.header("Location", prefix + "/players/" + id);
    }

    private void send(Context context, int status, String body) {
        context.status(status).contentType("application/json; charset=utf-8").result(body);
    }

    private String message(PlayerError error) {
        return switch (error) {
            case INVALID_NAME -> "El nombre debe tener entre 1 y 50 caracteres y no contener caracteres de control";
            case NAME_ALREADY_EXISTS -> "Ya existe un jugador con ese nombre";
            case PLAYER_NOT_FOUND -> "El jugador no existe";
            case INTERNAL_ERROR -> "No se pudo completar la operacion";
        };
    }
}
