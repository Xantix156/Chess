package software.ulpgc.chess.architecture.application.model;

public record State(
        Color turn,
        boolean whiteKingSideCastling,
        boolean whiteQueenSideCastling,
        boolean blackKingSideCastling,
        boolean blackQueenSideCastling,
        Square enPassantSquare,
        int halfmoveClock,
        int fullmoveNumber
) {
}
