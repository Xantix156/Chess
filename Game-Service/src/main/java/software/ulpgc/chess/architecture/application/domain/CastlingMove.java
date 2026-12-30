package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.domain.rules.MovementPath;
import software.ulpgc.chess.architecture.application.model.*;
import static software.ulpgc.chess.architecture.application.domain.Squares.*;

final class CastlingMove {
    private final KingSafety safety;

    CastlingMove(KingSafety safety) { this.safety = safety; }

    boolean matches(Piece piece, Move move) {
        return piece.isKing() && Math.abs(file(move.to()) - file(move.from())) == 2
                && rank(move.to()) == rank(move.from());
    }

    Board apply(Position position, Move move, Piece king) {
        int home = king.color() == Color.White ? 1 : 8;
        boolean kingSide = file(move.to()) == 6;
        Square rookFrom = square(kingSide ? 7 : 0, home);
        Square crossed = square(kingSide ? 5 : 3, home);
        requireLayout(position, move, king, home, kingSide, rookFrom);
        requireSafeCrossing(position.board(), move.from(), crossed, king.color());
        return position.board().move(move.from(), move.to()).move(rookFrom, crossed);
    }

    private void requireLayout(Position position, Move move, Piece king, int home, boolean kingSide, Square rookFrom) {
        Board board = position.board();
        boolean origin = move.from().equals(square(4, home));
        boolean destination = rank(move.to()) == home && (file(move.to()) == 2 || kingSide);
        if (!origin || !destination || !hasRight(position.state(), king.color(), kingSide)
                || !isRook(board.pieceAt(rookFrom), king.color())
                || !MovementPath.isClear(board, move.from(), rookFrom)) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
    }

    private boolean hasRight(State state, Color color, boolean kingSide) {
        return color == Color.White
                ? kingSide ? state.whiteKingSideCastling() : state.whiteQueenSideCastling()
                : kingSide ? state.blackKingSideCastling() : state.blackQueenSideCastling();
    }

    private boolean isRook(Piece piece, Color color) {
        return piece != null && piece.isRook() && piece.color() == color;
    }

    private void requireSafeCrossing(Board board, Square from, Square crossed, Color color) {
        if (safety.isAttacked(board, from, opposite(color))
                || safety.isAttacked(board.move(from, crossed), crossed, opposite(color))) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
    }
}
