package software.ulpgc.chess.infrastructure.adapters.persistence;

import software.ulpgc.chess.architecture.application.model.GameEvent;
import java.util.List;

record StoredGame(int version, String id, String createdAt, String initialFen, List<Event> history) {
    record Event(GameEvent.Type type, String from, String to, String promotion, String fen, String occurredAt) {}
}
