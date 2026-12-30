package software.ulpgc.chess.architecture.application.model;

public enum Promotion {
    Queen, Rook, Bishop, Knight;

    public Piece piece(Color color) {
        return switch (this) {
            case Queen -> color == Color.White ? Piece.WhiteQueen : Piece.BlackQueen;
            case Rook -> color == Color.White ? Piece.WhiteRook : Piece.BlackRook;
            case Bishop -> color == Color.White ? Piece.WhiteBishop : Piece.BlackBishop;
            case Knight -> color == Color.White ? Piece.WhiteKnight : Piece.BlackKnight;
        };
    }
}
