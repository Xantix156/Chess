package software.ulpgc.chess.architecture.application.domain.rules.piecemoves;

import software.ulpgc.chess.architecture.application.domain.rules.MovementPath;
import software.ulpgc.chess.architecture.application.domain.rules.PieceMovementRule;
import software.ulpgc.chess.architecture.application.model.Board;
import software.ulpgc.chess.architecture.application.model.Piece;
import software.ulpgc.chess.architecture.application.model.Square;

public class RookMovementRule implements PieceMovementRule {
    @Override
    public boolean attacks(Board board, Piece piece, Square from, Square to) {
        return !from.equals(to) && (from.file() == to.file() || from.rank() == to.rank())
                && MovementPath.isClear(board, from, to);
    }
}
