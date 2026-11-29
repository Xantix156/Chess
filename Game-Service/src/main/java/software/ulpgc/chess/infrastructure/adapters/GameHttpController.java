package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.JsonParseException;
import io.javalin.http.Context;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.GameResult;
import software.ulpgc.chess.architecture.application.usecases.CreateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.UpdateGameUseCase;

public class GameHttpController {
    private final CreateGameUseCase createGame;
    private final GetGameUseCase getGame;
    private final UpdateGameUseCase updateGame;
    private final GameJson json;

    public GameHttpController(CreateGameUseCase createGame, GetGameUseCase getGame,
                              UpdateGameUseCase updateGame, GameJson json) {
        this.createGame = createGame;
        this.getGame = getGame;
        this.updateGame = updateGame;
        this.json = json;
    }

    public void create(Context context) {
        if (!context.isJson()) {
            respond(context, 415, json.error("UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json"));
            return;
        }

        String fen;
        try {
            fen = json.fen(context.body());
        } catch (JsonParseException exception) {
            respond(context, 400, json.error("INVALID_REQUEST", "El cuerpo debe ser un objeto JSON valido"));
            return;
        }

        GameResult result = createGame.execute(fen);
        if (!result.succeeded()) {
            failure(context, result.error());
            return;
        }
        context.header("Location", "/games/" + result.game().id());
        respond(context, 201, json.created(result.game()));
    }

    public void get(Context context) {
        GameResult result = getGame.execute(context.pathParam("id"));
        if (!result.succeeded()) {
            failure(context, result.error());
            return;
        }
        respond(context, 200, json.game(result.game()));
    }

    public void update(Context context) {
        if (!context.isJson()) {
            respond(context, 415, json.error("UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json"));
            return;
        }
        String fen;
        try {
            fen = json.fen(context.body());
        } catch (JsonParseException exception) {
            respond(context, 400, json.error("INVALID_REQUEST", "El cuerpo debe ser un objeto JSON valido"));
            return;
        }
        GameResult result = updateGame.execute(context.pathParam("id"), fen);
        if (!result.succeeded()) {
            failure(context, result.error());
            return;
        }
        respond(context, 200, json.game(result.game()));
    }

    public void internalError(Context context) {
        failure(context, GameError.INTERNAL_ERROR);
    }

    private void failure(Context context, GameError error) {
        switch (error) {
            case INVALID_POSITION -> respond(context, 400,
                    json.error(error.name(), "El campo fen debe contener una posicion interpretable"));
            case GAME_NOT_FOUND -> respond(context, 404,
                    json.error(error.name(), "La partida no existe"));
            case INTERNAL_ERROR -> respond(context, 500,
                    json.error(error.name(), "No se pudo completar la operacion"));
        }
    }

    private void respond(Context context, int status, String body) {
        context.status(status).contentType("application/json; charset=utf-8").result(body);
    }
}
