package software.ulpgc.chess.architecture.application.model;

import java.time.Instant;
import java.util.Objects;

public record GameEvent(Move move, Position position, Instant occurredAt) {
    public GameEvent {
        Objects.requireNonNull(move);
        Objects.requireNonNull(position);
        Objects.requireNonNull(occurredAt);
    }
}
