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
        return of(rules.evaluate(position));
    }

    String of(Game game) {
        return game.resolution() == null ? of(game.position()) : of(game.resolution().outcome());
    }

    private String of(GameOutcome outcome) {
        if (outcome.status() == GameStatus.STALEMATE || outcome.status() == GameStatus.DRAW_AGREED) return "1/2-1/2";
        if (!outcome.finished()) return "*";
        return outcome.winner() == Color.White ? "1-0" : "0-1";
    }

    void require(Game game, String header, String marker) {
        if (!isResult(marker) || !marker.equals(header) || !marker.equals(of(game))) {
            throw new IllegalArgumentException("PGN result does not match the stored position");
        }
    }
}
