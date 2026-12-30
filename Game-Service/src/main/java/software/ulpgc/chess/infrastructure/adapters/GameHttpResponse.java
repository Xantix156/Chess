package software.ulpgc.chess.infrastructure.adapters;

import io.javalin.http.Context;
import software.ulpgc.chess.architecture.application.Operation;
import software.ulpgc.chess.architecture.application.model.*;

final class GameHttpResponse {
    private final GameJson json;
    private final Operation<Position, GameOutcomeResult> evaluate;

    GameHttpResponse(GameJson json, Operation<Position, GameOutcomeResult> evaluate) {
        this.json = json;
        this.evaluate = evaluate;
    }

    void created(Context context, GameResult result) {
        if (!succeeded(context, result)) return;
        String prefix = context.path().startsWith("/api/") ? "/api" : "";
        context.header("Location", prefix + "/games/" + result.game().id());
        send(context, 201, json.created(result.game()));
    }

    void game(Context context, GameResult result) {
        if (!succeeded(context, result)) return;
        var outcome = evaluate.execute(result.game().position());
        if (!outcome.succeeded()) failure(context, outcome.error());
        else send(context, 200, json.game(result.game(), outcome.outcome()));
    }

    void history(Context context, GameResult result) {
        if (succeeded(context, result)) send(context, 200, json.history(result.game()));
    }

    void legalMoves(Context context, Square from, LegalMovesResult result) {
        if (result.succeeded()) send(context, 200, json.legalMoves(from, result.destinations()));
        else failure(context, result.error());
    }

    void checkedMove(Context context, GameResult result) {
        if (result.error() == GameError.GAME_NOT_FOUND || result.error() == GameError.INTERNAL_ERROR) {
            failure(context, result.error());
        } else {
            send(context, 200, json.checkedMove(result.succeeded(), result.error()));
        }
    }

    void failure(Context context, GameError error) {
        error(context, status(error), error.name(), message(error));
    }

    void error(Context context, int status, String code, String message) {
        send(context, status, json.error(code, message));
    }

    private boolean succeeded(Context context, GameResult result) {
        if (result.succeeded()) return true;
        failure(context, result.error());
        return false;
    }

    private void send(Context context, int status, String body) {
        context.status(status).contentType("application/json; charset=utf-8").result(body);
    }

    private int status(GameError error) {
        return switch (error) {
            case INVALID_POSITION, INVALID_MOVE -> 400;
            case GAME_NOT_FOUND -> 404;
            case WRONG_TURN, GAME_FINISHED -> 409;
            case INTERNAL_ERROR -> 500;
        };
    }

    private String message(GameError error) {
        return switch (error) {
            case INVALID_POSITION -> "El campo fen debe contener una posicion interpretable";
            case GAME_NOT_FOUND -> "La partida no existe";
            case INVALID_MOVE -> "Movimiento no permitido. Revisa la pieza, el camino y la seguridad del rey.";
            case WRONG_TURN -> "Esa pieza no tiene el turno. Recarga la partida si otro usuario ha jugado.";
            case GAME_FINISHED -> "La partida ha terminado. Recarga para consultar el resultado.";
            case INTERNAL_ERROR -> "No se pudo completar la operacion";
        };
    }
}
