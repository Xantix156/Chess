package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.*;
import static software.ulpgc.chess.architecture.application.domain.Squares.*;

final class MoveStateTransition {
    State next(State state, Move move, Piece piece, Piece captured) {
        return new State(opposite(state.turn()),
                retains(state.whiteKingSideCastling(), Piece.WhiteKing, Piece.WhiteRook, "h1", move, piece, captured),
                retains(state.whiteQueenSideCastling(), Piece.WhiteKing, Piece.WhiteRook, "a1", move, piece, captured),
                retains(state.blackKingSideCastling(), Piece.BlackKing, Piece.BlackRook, "h8", move, piece, captured),
                retains(state.blackQueenSideCastling(), Piece.BlackKing, Piece.BlackRook, "a8", move, piece, captured),
                enPassant(piece, move), halfmoveClock(state, piece, captured),
                state.fullmoveNumber() + (state.turn() == Color.Black ? 1 : 0));
    }

    private Square enPassant(Piece piece, Move move) {
        return piece.isPawn() && Math.abs(rank(move.to()) - rank(move.from())) == 2
                ? square(file(move.from()), (rank(move.from()) + rank(move.to())) / 2) : null;
    }

    private int halfmoveClock(State state, Piece piece, Piece captured) {
        return piece.isPawn() || captured != null ? 0 : state.halfmoveClock() + 1;
    }

    private boolean retains(boolean right, Piece king, Piece rook, String corner, Move move, Piece piece, Piece captured) {
        return right && piece != king && !(piece == rook && move.from().equals(Square.at(corner)))
                && !(captured == rook && move.to().equals(Square.at(corner)));
    }
}
