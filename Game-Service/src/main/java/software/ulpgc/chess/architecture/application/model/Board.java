package software.ulpgc.chess.architecture.application.model;

import java.util.HashMap;
import java.util.Map;
import java.util.List;

public class Board {

    private final Map<Square, Piece> pieces;

    public static Board initial() {
        return new Board(initialPieces());
    }

    private static Map<Square, Piece> initialPieces() {
        Map<Square, Piece> pieces = new HashMap<>();
        addSide(pieces, Rank.R1, Rank.R2, Piece.WhitePawn, List.of(
                Piece.WhiteRook, Piece.WhiteKnight, Piece.WhiteBishop, Piece.WhiteQueen,
                Piece.WhiteKing, Piece.WhiteBishop, Piece.WhiteKnight, Piece.WhiteRook));
        addSide(pieces, Rank.R8, Rank.R7, Piece.BlackPawn, List.of(
                Piece.BlackRook, Piece.BlackKnight, Piece.BlackBishop, Piece.BlackQueen,
                Piece.BlackKing, Piece.BlackBishop, Piece.BlackKnight, Piece.BlackRook));
        return pieces;
    }

    private static void addSide(Map<Square, Piece> pieces, Rank home, Rank pawns, Piece pawn, List<Piece> backRank) {
        for (File file : File.values()) {
            pieces.put(new Square(file, home), backRank.get(file.ordinal()));
            pieces.put(new Square(file, pawns), pawn);
        }
    }

    public Board move(Square from, Square to) {
        Piece piece = pieceAt(from);
        Map<Square, Piece> movedPieces = new HashMap<>(pieces);
        movedPieces.remove(from);
        movedPieces.put(to, piece);
        return new Board(movedPieces);
    }

    public Board(Map<Square, Piece> pieces) {
        this.pieces = Map.copyOf(pieces);
    }

    public Board without(Square square) {
        Map<Square, Piece> result = new HashMap<>(pieces);
        result.remove(square);
        return new Board(result);
    }

    public Board withPiece(Square square, Piece piece) {
        Map<Square, Piece> result = new HashMap<>(pieces);
        result.put(square, piece);
        return new Board(result);
    }

    Piece pieceAt(File file, Rank rank) {
        return pieceAt(new Square(file, rank));
    }

    private Piece pieceAt(String square) {
        return pieceAt(Square.at(square));
    }

    public Piece pieceAt(Square square) {
        return pieces.get(square);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Board board && pieces.equals(board.pieces);
    }

    @Override
    public int hashCode() {
        return pieces.hashCode();
    }
}
