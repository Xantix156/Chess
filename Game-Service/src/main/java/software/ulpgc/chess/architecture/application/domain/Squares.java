package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.model.File;
import java.util.Arrays;
import java.util.List;

final class Squares {
    private static final List<Square> ALL = Arrays.stream(File.values())
            .flatMap(file -> Arrays.stream(Rank.values()).map(rank -> new Square(file, rank))).toList();

    private Squares() {}

    static List<Square> all() { return ALL; }

    static boolean valid(Square square) {
        return square != null && square.file() != null && square.rank() != null;
    }

    static int file(Square square) { return square.file().getSymbol() - 'a'; }
    static int rank(Square square) { return square.rank().getValue(); }
    static int direction(Piece piece) { return piece.color() == Color.White ? 1 : -1; }
    static Color opposite(Color color) { return color == Color.White ? Color.Black : Color.White; }

    static Square square(int file, int rank) {
        return new Square(File.values()[file], Rank.values()[rank - 1]);
    }
}
