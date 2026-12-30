package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.model.File;
import java.util.Arrays;
import java.util.List;

final class PgnSquares {
    private static final List<Square> ALL = Arrays.stream(File.values())
            .flatMap(file -> Arrays.stream(Rank.values()).map(rank -> new Square(file, rank))).toList();

    private PgnSquares() {}

    static List<Square> all() { return ALL; }

    static String coordinate(Square square) {
        return "" + square.file().getSymbol() + square.rank().getValue();
    }

    static String letter(Piece piece) {
        if (piece.isPawn()) return "";
        if (piece.isKnight()) return "N";
        if (piece.isBishop()) return "B";
        if (piece.isRook()) return "R";
        return piece.isQueen() ? "Q" : "K";
    }

    static boolean promotes(Piece piece, Square to) {
        return piece.isPawn() && (to.rank() == Rank.R1 || to.rank() == Rank.R8);
    }

    static boolean castle(Piece piece, Move move) {
        return piece.isKing() && Math.abs(move.to().file().ordinal() - move.from().file().ordinal()) == 2;
    }
}
