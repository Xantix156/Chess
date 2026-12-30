package software.ulpgc.chess.architecture.application.domain.rules.piecemoves;

import software.ulpgc.chess.architecture.application.domain.rules.MovementPath;
import software.ulpgc.chess.architecture.application.domain.rules.PieceMovementRule;
import software.ulpgc.chess.architecture.application.model.Board;
import software.ulpgc.chess.architecture.application.model.Color;
import software.ulpgc.chess.architecture.application.model.Move;
import software.ulpgc.chess.architecture.application.model.Piece;
import software.ulpgc.chess.architecture.application.model.Square;

public class PawnMovementRule implements PieceMovementRule {
    @Override
    public boolean canMove(Board board, Piece piece, Move move) {
        if (board.pieceAt(move.to()) != null) return attacks(board, piece, move.from(), move.to());
        if (move.from().file() != move.to().file()) return false;
        int dy = move.to().rank().getValue() - move.from().rank().getValue();
        int direction = direction(piece);
        if (dy == direction) return true;
        int start = piece.color() == Color.White ? 2 : 7;
        return move.from().rank().getValue() == start && dy == 2 * direction
                && MovementPath.isClear(board, move.from(), move.to());
    }

    @Override
    public boolean attacks(Board board, Piece piece, Square from, Square to) {
        return Math.abs(to.file().ordinal() - from.file().ordinal()) == 1
                && to.rank().getValue() - from.rank().getValue() == direction(piece);
    }

    private int direction(Piece piece) {
        return piece.color() == Color.White ? 1 : -1;
    }
}
