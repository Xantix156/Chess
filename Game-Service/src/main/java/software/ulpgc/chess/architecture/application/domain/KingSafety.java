package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.*;
import static software.ulpgc.chess.architecture.application.domain.Squares.opposite;

final class KingSafety {
    private final PieceMovements movements;

    KingSafety(PieceMovements movements) { this.movements = movements; }

    boolean playable(Board board) {
        return kingSquare(board, Color.White) != null && kingSquare(board, Color.Black) != null;
    }

    Square kingSquare(Board board, Color color) {
        var kings = Squares.all().stream().filter(square -> isKing(board.pieceAt(square), color)).toList();
        return kings.size() == 1 ? kings.getFirst() : null;
    }

    boolean isAttacked(Board board, Square target, Color attacker) {
        return Squares.all().stream().anyMatch(from -> attacks(board, from, target, attacker));
    }

    void requireSafe(Board board, Color color) {
        if (isAttacked(board, kingSquare(board, color), opposite(color))) {
            throw new InvalidMoveException(GameError.INVALID_MOVE);
        }
    }

    private boolean attacks(Board board, Square from, Square target, Color attacker) {
        Piece piece = board.pieceAt(from);
        return piece != null && piece.color() == attacker
                && movements.forPiece(piece).attacks(board, piece, from, target);
    }

    private boolean isKing(Piece piece, Color color) {
        return piece != null && piece.isKing() && piece.color() == color;
    }
}
