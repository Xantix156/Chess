package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.model.*;
import java.time.Instant;
import java.util.regex.Pattern;

final class PgnMoveMetadata {
    private static final Pattern TIME = Pattern.compile("\\[%timestamp ([^]]+)]");

    GameEvent apply(GameEvent event, String comment) {
        var timestamp = TIME.matcher(comment);
        Instant time = timestamp.find() ? Instant.parse(timestamp.group(1)) : event.occurredAt();
        Move move = event.move();
        if (comment.contains("[%promotion default]")) {
            if (move.promotion() != Promotion.Queen) throw new IllegalArgumentException("Invalid implicit promotion");
            move = new Move(move.from(), move.to());
        }
        return new GameEvent(move, event.position(), time);
    }
}
