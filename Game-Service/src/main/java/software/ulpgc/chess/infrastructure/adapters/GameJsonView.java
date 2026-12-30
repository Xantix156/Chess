package software.ulpgc.chess.infrastructure.adapters;

import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.model.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

final class GameJsonView {
    private final FenPositionSerializer positions = new FenPositionSerializer();

    Object game(Game game, GameOutcome outcome) {
        var result = new OutcomeResponse(outcome.status(), outcome.winner(), coordinate(outcome.checkedKing()));
        return new GameResponse(game.id(), position(game.position()), result);
    }

    Object history(Game game) {
        var events = IntStream.range(0, game.history().size())
                .mapToObj(index -> event(index + 1, game.history().get(index))).toList();
        return new HistoryResponse(game.id(), game.createdAt().toString(),
                positions.serialize(game.initialPosition()), events);
    }

    private PositionResponse position(Position position) {
        return new PositionResponse(board(position.board()), state(position.state()));
    }

    private Map<String, Piece> board(Board board) {
        Map<String, Piece> result = new LinkedHashMap<>();
        for (Rank rank : Rank.values()) {
            for (File file : File.values()) addPiece(result, board, new Square(file, rank));
        }
        return result;
    }

    private void addPiece(Map<String, Piece> result, Board board, Square square) {
        Piece piece = board.pieceAt(square);
        if (piece != null) result.put(coordinate(square), piece);
    }

    private StateResponse state(State state) {
        return new StateResponse(state.turn(), state.whiteKingSideCastling(), state.whiteQueenSideCastling(),
                state.blackKingSideCastling(), state.blackQueenSideCastling(), coordinate(state.enPassantSquare()),
                state.halfmoveClock(), state.fullmoveNumber());
    }

    private HistoryEventResponse event(int index, GameEvent event) {
        return new HistoryEventResponse(index, event.type(), move(event.move()),
                positions.serialize(event.position()), event.occurredAt().toString());
    }

    private MoveResponse move(Move move) {
        return move == null ? null : new MoveResponse(coordinate(move.from()), coordinate(move.to()),
                move.promotion() == null ? null : move.promotion().name());
    }

    static String coordinate(Square square) {
        return square == null ? null : "" + square.file().getSymbol() + square.rank().getValue();
    }

    private record MoveResponse(String from, String to, String promotion) {}
    private record HistoryResponse(String id, String createdAt, String initialFen, List<HistoryEventResponse> events) {}
    private record HistoryEventResponse(int index, GameEvent.Type type, MoveResponse move, String fen, String occurredAt) {}
    private record GameResponse(String id, PositionResponse position, OutcomeResponse outcome) {}
    private record OutcomeResponse(GameStatus status, Color winner, String checkedKing) {}
    private record PositionResponse(Map<String, Piece> board, StateResponse state) {}
    private record StateResponse(Color turn, boolean whiteKingSideCastling, boolean whiteQueenSideCastling,
                                 boolean blackKingSideCastling, boolean blackQueenSideCastling,
                                 String enPassantSquare, int halfmoveClock, int fullmoveNumber) {}
}
