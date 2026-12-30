package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.*;
import static software.ulpgc.chess.architecture.application.domain.Squares.*;

final class EnPassantMove {
    Square capturedSquare(Position position, Piece piece, Move move) {
        if (!matches(position, piece, move)) return null;
        Square captured = square(file(move.to()), rank(move.from()));
        Piece pawn = position.board().pieceAt(captured);
        return pawn != null && pawn.isPawn() && pawn.color() != piece.color() ? captured : null;
    }

    private boolean matches(Position position, Piece piece, Move move) {
        return piece.isPawn() && position.board().pieceAt(move.to()) == null
                && move.to().equals(position.state().enPassantSquare())
                && rank(move.from()) == (piece.color() == Color.White ? 5 : 4)
                && Math.abs(file(move.to()) - file(move.from())) == 1
                && rank(move.to()) - rank(move.from()) == direction(piece);
    }
}
