package software.ulpgc.chess.architecture.application.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

public record Game(String id, Position initialPosition, List<GameEvent> history, Instant createdAt,
                   GameResolution resolution, Color drawOffer)
        implements Iterable<Position> {
    public Game {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("A game needs an identifier");
        Objects.requireNonNull(initialPosition);
        Objects.requireNonNull(createdAt);
        history = List.copyOf(history);
        if (resolution != null && drawOffer != null) throw new IllegalArgumentException("A finished game cannot have a draw offer");
    }

    public Game(String id, Position initialPosition, List<GameEvent> history, Instant createdAt) {
        this(id, initialPosition, history, createdAt, null, null);
    }

    public Game withAgreement(GameResolution resolution, Color drawOffer) {
        return new Game(id, initialPosition, history, createdAt, resolution, drawOffer);
    }

    public Game(String id, Position position) {
        this(id, position, List.of(), Instant.now());
    }

    public Position position() {
        return history.isEmpty() ? initialPosition : history.getLast().position();
    }

    public List<Move> moves() {
        return history.stream().map(GameEvent::move).toList();
    }

    public List<Position> positions() {
        return Stream.concat(Stream.of(initialPosition), history.stream().map(GameEvent::position)).toList();
    }

    public Game add(Move move, UnaryOperator<Position> transition, Observer... observers) {
        Position current = position();
        for (Observer observer : observers) observer.check(current, move);
        Objects.requireNonNull(move);
        return append(new GameEvent(move, transition.apply(current), Instant.now()));
    }

    private Game append(GameEvent event) {
        List<GameEvent> events = new ArrayList<>(history);
        events.add(event);
        Color offer = drawOffer == position().state().turn() ? drawOffer : null;
        return new Game(id, initialPosition, events, createdAt, resolution, offer);
    }

    @Override
    public Iterator<Position> iterator() {
        return positions().iterator();
    }
}
