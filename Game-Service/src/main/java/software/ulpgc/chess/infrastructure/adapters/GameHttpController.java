package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.JsonParseException;
import io.javalin.http.Context;
import software.ulpgc.chess.architecture.application.model.GameError;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.usecases.EvaluateGameUseCase;
import software.ulpgc.chess.architecture.application.model.GameResult;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.model.Square;
import software.ulpgc.chess.architecture.application.usecases.GetLegalMovesUseCase;
import software.ulpgc.chess.architecture.application.usecases.CreateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.GetGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.UpdateGameUseCase;
import software.ulpgc.chess.architecture.application.usecases.MakeMoveUseCase;

public class GameHttpController {
    private final CreateGameUseCase createGame;
    private final GetGameUseCase getGame;
    private final UpdateGameUseCase updateGame;
    private final MakeMoveUseCase makeMove;
    private final GetLegalMovesUseCase getLegalMoves;
    private final EvaluateGameUseCase evaluateGame;
    private final GameJson json;

    public GameHttpController(CreateGameUseCase createGame, GetGameUseCase getGame,
                              UpdateGameUseCase updateGame, MakeMoveUseCase makeMove,
                              GetLegalMovesUseCase getLegalMoves, EvaluateGameUseCase evaluateGame, GameJson json) {
        this.createGame = createGame;
        this.getGame = getGame;
        this.updateGame = updateGame;
        this.makeMove = makeMove;
        this.getLegalMoves = getLegalMoves;
        this.evaluateGame = evaluateGame;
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
        respondGame(context, result.game());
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
        respondGame(context, result.game());
    }

    public void move(Context context) {
        if (!context.isJson()) {
            respond(context, 415, json.error("UNSUPPORTED_MEDIA_TYPE", "Se requiere application/json"));
            return;
        }
        Move move;
        try {
            move = json.move(context.body());
        } catch (JsonParseException exception) {
            respond(context, 400, json.error("INVALID_REQUEST", "El cuerpo debe ser un objeto JSON valido"));
            return;
        } catch (IllegalArgumentException exception) {
            failure(context, GameError.INVALID_MOVE);
            return;
        }
        GameResult result = makeMove.execute(context.pathParam("id"), move);
        if (!result.succeeded()) {
            failure(context, result.error());
            return;
        }
        respondGame(context, result.game());
    }

    public void internalError(Context context) {
        failure(context, GameError.INTERNAL_ERROR);
    }

    public void legalMoves(Context context) {
        Square from;
        try {
            from = json.square(context.queryParam("from"));
        } catch (IllegalArgumentException exception) {
            failure(context, GameError.INVALID_MOVE);
            return;
        }
        var result = getLegalMoves.execute(context.pathParam("id"), from);
        if (!result.succeeded()) {
            failure(context, result.error());
            return;
        }
        respond(context, 200, json.legalMoves(from, result.destinations()));
    }

    private void failure(Context context, GameError error) {
        switch (error) {
            case INVALID_POSITION -> respond(context, 400,
                    json.error(error.name(), "El campo fen debe contener una posicion interpretable"));
            case GAME_NOT_FOUND -> respond(context, 404,
                    json.error(error.name(), "La partida no existe"));
            case INVALID_MOVE -> respond(context, 400,
                    json.error(error.name(), "Movimiento no permitido. Revisa la pieza, el camino y la seguridad del rey."));
            case WRONG_TURN -> respond(context, 409,
                    json.error(error.name(), "Esa pieza no tiene el turno. Recarga la partida si otro usuario ha jugado."));
            case GAME_FINISHED -> respond(context, 409,
                    json.error(error.name(), "La partida ha terminado. Recarga para consultar el resultado."));
            case INTERNAL_ERROR -> respond(context, 500,
                    json.error(error.name(), "No se pudo completar la operacion"));
        }
    }

    private void respond(Context context, int status, String body) {
        context.status(status).contentType("application/json; charset=utf-8").result(body);
    }

    private void respondGame(Context context, Game game) {
        var result = evaluateGame.execute(game.position());
        if (!result.succeeded()) {
            failure(context, result.error());
            return;
        }
        respond(context, 200, json.game(game, result.outcome()));
    }
}
