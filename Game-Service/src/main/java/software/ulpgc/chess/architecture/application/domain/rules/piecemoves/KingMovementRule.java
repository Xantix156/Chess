package software.ulpgc.chess.architecture.application.domain.rules.piecemoves;

import software.ulpgc.chess.architecture.application.domain.rules.PieceMovementRule;
import software.ulpgc.chess.architecture.application.model.Board;
import software.ulpgc.chess.architecture.application.model.Piece;
import software.ulpgc.chess.architecture.application.model.Square;

public class KingMovementRule implements PieceMovementRule {
    @Override
    public boolean attacks(Board board, Piece piece, Square from, Square to) {
        int dx = Math.abs(to.file().ordinal() - from.file().ordinal());
        int dy = Math.abs(to.rank().ordinal() - from.rank().ordinal());
        return Math.max(dx, dy) == 1;
    }
}
