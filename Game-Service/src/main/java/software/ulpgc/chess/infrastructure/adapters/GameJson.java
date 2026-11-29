package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.Gson;
import software.ulpgc.chess.architecture.application.model.Color;
import software.ulpgc.chess.architecture.application.model.File;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.model.Piece;
import software.ulpgc.chess.architecture.application.model.Rank;
import software.ulpgc.chess.architecture.application.model.Square;
import software.ulpgc.chess.architecture.application.model.State;

import java.util.LinkedHashMap;
import java.util.Map;

public class GameJson {
    private final Gson gson;

    public GameJson(Gson gson) {
        this.gson = gson;
    }

    public String fen(String body) {
        CreateGameRequest request = gson.fromJson(body, CreateGameRequest.class);
        return request == null ? null : request.fen();
    }

    public String created(Game game) {
        return gson.toJson(new CreatedGameResponse(game.id()));
    }

    public String game(Game game) {
        Map<String, Piece> board = new LinkedHashMap<>();
        for (Rank rank : Rank.values()) {
            for (File file : File.values()) {
                Piece piece = game.position().board().pieceAt(new Square(file, rank));
                if (piece != null) board.put("" + file.getSymbol() + rank.getValue(), piece);
            }
        }
        State state = game.position().state();
        StateResponse stateResponse = new StateResponse(
                state.turn(), state.whiteKingSideCastling(), state.whiteQueenSideCastling(),
                state.blackKingSideCastling(), state.blackQueenSideCastling(),
                coordinate(state.enPassantSquare()), state.halfmoveClock(), state.fullmoveNumber());
        return gson.toJson(new GameResponse(game.id(), new PositionResponse(board, stateResponse)));
    }

    public String error(String code, String message) {
        return gson.toJson(new ErrorResponse(code, message));
    }

    private String coordinate(Square square) {
        return square == null ? null : "" + square.file().getSymbol() + square.rank().getValue();
    }

    private record CreateGameRequest(String fen) {}
    private record CreatedGameResponse(String id) {}
    private record ErrorResponse(String error, String message) {}
    private record GameResponse(String id, PositionResponse position) {}
    private record PositionResponse(Map<String, Piece> board, StateResponse state) {}
    private record StateResponse(Color turn, boolean whiteKingSideCastling, boolean whiteQueenSideCastling,
                                 boolean blackKingSideCastling, boolean blackQueenSideCastling,
                                 String enPassantSquare, int halfmoveClock, int fullmoveNumber) {}
}
