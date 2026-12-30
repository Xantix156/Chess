package software.ulpgc.chess.infrastructure.adapters;

import io.javalin.http.Context;
import software.ulpgc.chess.architecture.application.Operation;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.usecases.*;

public class GameHttpController {
    private final Operation<String, GameResult> createGame;
    private final Operation<String, GameResult> getGame;
    private final Operation<UpdateGameUseCase.Input, GameResult> updateGame;
    private final Operation<MakeMoveUseCase.Input, GameResult> makeMove;
    private final Operation<GetLegalMovesUseCase.Input, LegalMovesResult> getLegalMoves;
    private final Operation<CheckMoveUseCase.Input, GameResult> checkMove;
    private final GameHttpResponse response;
    private final GameHttpRequest request;

    public GameHttpController(CreateGameUseCase createGame, GetGameUseCase getGame,
                              UpdateGameUseCase updateGame, MakeMoveUseCase makeMove,
                              GetLegalMovesUseCase getLegalMoves, EvaluateGameUseCase evaluateGame,
                              CheckMoveUseCase checkMove, GameJson json) {
        this.createGame = createGame;
        this.getGame = getGame;
        this.updateGame = updateGame;
        this.makeMove = makeMove;
        this.getLegalMoves = getLegalMoves;
        this.checkMove = checkMove;
        this.response = new GameHttpResponse(json, evaluateGame);
        this.request = new GameHttpRequest(json, response);
    }

    public void create(Context context) {
        request.json(context, JavalinContextInput::fen, fen -> response.created(context, createGame.execute(fen)));
    }

    public void get(Context context) {
        response.game(context, getGame.execute(id(context)));
    }

    public void update(Context context) {
        request.json(context, JavalinContextInput::fen, fen ->
                response.game(context, updateGame.execute(new UpdateGameUseCase.Input(id(context), fen))));
    }

    public void move(Context context) {
        request.json(context, JavalinContextInput::move, move ->
                response.game(context, makeMove.execute(new MakeMoveUseCase.Input(id(context), move))));
    }

    public void legalMoves(Context context) {
        request.read(context, JavalinContextInput::from, from -> response.legalMoves(context, from,
                getLegalMoves.execute(new GetLegalMovesUseCase.Input(id(context), from))));
    }

    public void history(Context context) {
        response.history(context, getGame.execute(id(context)));
    }

    public void checkMove(Context context) {
        request.json(context, JavalinContextInput::move, move ->
                response.checkedMove(context, checkMove.execute(new CheckMoveUseCase.Input(id(context), move))));
    }

    public void internalError(Context context) {
        response.failure(context, GameError.INTERNAL_ERROR);
    }

    private String id(Context context) {
        return context.pathParam("id");
    }
}
