package software.ulpgc.chess.architecture.application.domain.rules;

import software.ulpgc.chess.architecture.application.model.Board;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.model.Piece;
import software.ulpgc.chess.architecture.application.model.Square;

public interface PieceMovementRule {
    default boolean canMove(Board board, Piece piece, Move move) {
        return attacks(board, piece, move.from(), move.to());
    }

    boolean attacks(Board board, Piece piece, Square from, Square to);
}
