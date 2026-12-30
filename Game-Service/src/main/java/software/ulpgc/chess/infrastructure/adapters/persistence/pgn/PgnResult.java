package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import java.util.Set;

final class PgnResult {
    private static final Set<String> VALUES = Set.of("*", "1-0", "0-1", "1/2-1/2");
    private final MoveRules rules;

    PgnResult(MoveRules rules) { this.rules = rules; }

    static boolean isResult(String value) { return VALUES.contains(value); }

    String of(Position position) {
        GameOutcome outcome = rules.evaluate(position);
        if (outcome.status() == GameStatus.STALEMATE) return "1/2-1/2";
        if (outcome.status() != GameStatus.CHECKMATE) return "*";
        return outcome.winner() == Color.White ? "1-0" : "0-1";
    }

    void require(Position position, String header, String marker) {
        if (!isResult(marker) || !marker.equals(header) || !marker.equals(of(position))) {
            throw new IllegalArgumentException("PGN result does not match the stored position");
        }
    }
}
