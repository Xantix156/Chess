package software.ulpgc.chess.infrastructure.adapters;

import com.google.gson.Gson;
import software.ulpgc.chess.architecture.application.model.Color;
import software.ulpgc.chess.architecture.application.model.File;
import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.model.GameOutcome;
import software.ulpgc.chess.architecture.application.model.GameStatus;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.model.Piece;
import software.ulpgc.chess.architecture.application.model.Promotion;
import software.ulpgc.chess.architecture.application.model.Rank;
import software.ulpgc.chess.architecture.application.model.Square;
import software.ulpgc.chess.architecture.application.model.State;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

public class GameJson {
    private final Gson gson;

    public GameJson(Gson gson) {
        this.gson = gson;
    }

    public String fen(String body) {
        CreateGameRequest request = gson.fromJson(body, CreateGameRequest.class);
        return request == null ? null : request.fen();
    }

    public Move move(String body) {
        MoveRequest request = gson.fromJson(body, MoveRequest.class);
        if (request == null || request.from() == null || request.to() == null) return null;
        if (!request.from().matches("[a-hA-H][1-8]") || !request.to().matches("[a-hA-H][1-8]")) {
            throw new IllegalArgumentException("Invalid coordinates");
        }
        Promotion promotion = request.promotion() == null ? null : Promotion.valueOf(request.promotion());
        return new Move(Square.at(request.from()), Square.at(request.to()), promotion);
    }

    public String created(Game game) {
        return gson.toJson(new CreatedGameResponse(game.id()));
    }

    public Square square(String value) {
        if (value == null || !value.matches("[a-hA-H][1-8]")) {
            throw new IllegalArgumentException("Invalid coordinates");
        }
        return Square.at(value);
    }

    public String legalMoves(Square from, List<Square> destinations) {
        return gson.toJson(new LegalMovesResponse(coordinate(from), destinations.stream().map(this::coordinate).toList()));
    }

    public String game(Game game, GameOutcome outcome) {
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
        return gson.toJson(new GameResponse(game.id(), new PositionResponse(board, stateResponse),
                new OutcomeResponse(outcome.status(), outcome.winner(), coordinate(outcome.checkedKing()))));
    }

    public String error(String code, String message) {
        return gson.toJson(new ErrorResponse(code, message));
    }

    private String coordinate(Square square) {
        return square == null ? null : "" + square.file().getSymbol() + square.rank().getValue();
    }

    private record CreateGameRequest(String fen) {}
    private record MoveRequest(String from, String to, String promotion) {}
    private record LegalMovesResponse(String from, List<String> destinations) {}
    private record CreatedGameResponse(String id) {}
    private record ErrorResponse(String error, String message) {}
    private record GameResponse(String id, PositionResponse position, OutcomeResponse outcome) {}
    private record OutcomeResponse(GameStatus status, Color winner, String checkedKing) {}
    private record PositionResponse(Map<String, Piece> board, StateResponse state) {}
    private record StateResponse(Color turn, boolean whiteKingSideCastling, boolean whiteQueenSideCastling,
                                 boolean blackKingSideCastling, boolean blackQueenSideCastling,
                                 String enPassantSquare, int halfmoveClock, int fullmoveNumber) {}
}
