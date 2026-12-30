package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.domain.InvalidMoveException;
import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import java.util.List;

final class SanDisambiguation {
    private final MoveRules rules;

    SanDisambiguation(MoveRules rules) { this.rules = rules; }

    String of(Position position, Move move, Piece piece) {
        List<Square> alternatives = PgnSquares.all().stream()
                .filter(from -> !from.equals(move.from()) && position.board().pieceAt(from) == piece)
                .filter(from -> canReach(position, from, move.to())).toList();
        if (alternatives.isEmpty()) return "";
        if (alternatives.stream().noneMatch(from -> from.file() == move.from().file())) {
            return String.valueOf(move.from().file().getSymbol());
        }
        if (alternatives.stream().noneMatch(from -> from.rank() == move.from().rank())) {
            return String.valueOf(move.from().rank().getValue());
        }
        return PgnSquares.coordinate(move.from());
    }

    private boolean canReach(Position position, Square from, Square to) {
        try {
            rules.apply(position, new Move(from, to));
            return true;
        } catch (InvalidMoveException exception) {
            return false;
        }
    }
}
