package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class PgnHistoryReader {
    private final MoveRules rules;
    private final SanNotation notation;
    private final PgnMoveMetadata metadata = new PgnMoveMetadata();

    PgnHistoryReader(MoveRules rules) {
        this.rules = rules;
        this.notation = new SanNotation(rules);
    }

    List<GameEvent> read(PgnDocument document, Position initial, Instant fallbackTime) {
        List<GameEvent> events = new ArrayList<>();
        Position position = initial;
        for (String token : document.moves()) {
            if (token.startsWith("{")) comment(events, token);
            else if (token.matches("\\d+\\.+")) requireNumber(position, token);
            else if (!PgnResult.isResult(token) && !token.matches("\\$\\d+")) {
                Move move = notation.read(position, token.replaceAll("[!?]+$", ""));
                position = rules.apply(position, move);
                events.add(new GameEvent(move, position, fallbackTime));
            }
        }
        return List.copyOf(events);
    }

    private void comment(List<GameEvent> events, String token) {
        if (events.isEmpty()) {
            if (token.contains("[%timestamp") || token.contains("[%promotion")) {
                throw new IllegalArgumentException("Move metadata without a move");
            }
        } else {
            int last = events.size() - 1;
            events.set(last, metadata.apply(events.get(last), token));
        }
    }

    private void requireNumber(Position position, String token) {
        int number = Integer.parseInt(token.replace(".", ""));
        if (number != position.state().fullmoveNumber()) throw new IllegalArgumentException("Incorrect PGN move number");
    }
}
