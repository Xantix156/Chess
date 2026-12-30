package software.ulpgc.chess.architecture.application.domain;

import org.junit.jupiter.api.Test;
import software.ulpgc.chess.architecture.application.model.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class GameHistoryTest {
    private final MoveRules rules = new MoveRules();
    private final Position initial = new Position(Board.initial(),
            new State(Color.White, true, true, true, true, null, 0, 1));

    @Test
    void recordsMovesAndIteratesPositionsWithoutChangingPreviousSnapshots() {
        Game original = new Game("game-1", initial);
        Move first = move("e2", "e4");
        Move second = move("e7", "e5");
        Game white = original.add(first, position -> rules.apply(position, first));
        Game black = white.add(second, position -> rules.apply(position, second));

        assertTrue(original.history().isEmpty());
        assertEquals(1, white.history().size());
        assertEquals(List.of(first, second), black.moves());
        List<Position> replay = new ArrayList<>();
        black.forEach(replay::add);
        assertEquals(List.of(initial, white.position(), black.position()), replay);
        assertEquals(original.createdAt(), black.createdAt());
        assertThrows(UnsupportedOperationException.class, () -> black.history().clear());
        assertThrows(UnsupportedOperationException.class, () -> black.moves().clear());
    }

    @Test
    void observersSeeTheCurrentPositionAndCanPreventTheTransition() {
        Move first = move("e2", "e4");
        Game original = new Game("game-1", initial);
        List<Color> turns = new ArrayList<>();
        Observer observer = (position, move) -> turns.add(position.state().turn());
        Game white = original.add(first, position -> rules.apply(position, first), observer);
        Move second = move("e7", "e5");
        white.add(second, position -> rules.apply(position, second), observer);
        assertEquals(List.of(Color.White, Color.Black), turns);

        AtomicBoolean applied = new AtomicBoolean();
        assertThrows(InvalidMoveException.class, () -> white.add(second, position -> {
            applied.set(true);
            return position;
        }, (position, move) -> { throw new InvalidMoveException(GameError.INVALID_MOVE); }));
        assertFalse(applied.get());
        assertEquals(1, white.history().size());
    }

    @Test
    void historyEventsRequireAMoveAndItsResultingPosition() {
        var time = java.time.Instant.now();
        assertThrows(NullPointerException.class, () -> new GameEvent(null, initial, time));
        assertThrows(NullPointerException.class, () -> new GameEvent(move("e2", "e4"), null, time));
    }

    private Move move(String from, String to) {
        return new Move(Square.at(from), Square.at(to));
    }
}
