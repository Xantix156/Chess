package software.ulpgc.chess.architecture.application.domain.rules;

import software.ulpgc.chess.architecture.application.model.Board;
import software.ulpgc.chess.architecture.application.model.File;
import software.ulpgc.chess.architecture.application.model.Rank;
import software.ulpgc.chess.architecture.application.model.Square;

public final class MovementPath {
    private MovementPath() {
    }

    public static boolean isClear(Board board, Square from, Square to) {
        int dx = to.file().ordinal() - from.file().ordinal();
        int dy = to.rank().ordinal() - from.rank().ordinal();
        if (dx != 0 && dy != 0 && Math.abs(dx) != Math.abs(dy)) return false;
        int stepX = Integer.signum(dx);
        int stepY = Integer.signum(dy);
        int x = from.file().ordinal() + stepX;
        int y = from.rank().ordinal() + stepY;
        while (x != to.file().ordinal() || y != to.rank().ordinal()) {
            if (board.pieceAt(new Square(File.values()[x], Rank.values()[y])) != null) return false;
            x += stepX;
            y += stepY;
        }
        return true;
    }
}
