package software.ulpgc.chess.architecture.application.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

public record Game(String id, Position initialPosition, List<GameEvent> history, Instant createdAt)
        implements Iterable<Position> {
    public Game {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("A game needs an identifier");
        Objects.requireNonNull(initialPosition);
        Objects.requireNonNull(createdAt);
        history = List.copyOf(history);
    }

    public Game(String id, Position position) {
        this(id, position, List.of(), Instant.now());
    }

    public Position position() {
        return history.isEmpty() ? initialPosition : history.getLast().position();
    }

    public List<Move> moves() {
        return history.stream().filter(event -> event.type() == GameEvent.Type.MOVE)
                .map(GameEvent::move).toList();
    }

    public List<Position> positions() {
        return Stream.concat(Stream.of(initialPosition), history.stream().map(GameEvent::position)).toList();
    }

    public Game add(Move move, UnaryOperator<Position> transition, Observer... observers) {
        Position current = position();
        for (Observer observer : observers) observer.check(current, move);
        Objects.requireNonNull(move);
        return append(new GameEvent(GameEvent.Type.MOVE, move, transition.apply(current), Instant.now()));
    }

    public Game replacePosition(Position position) {
        if (position().equals(position)) return this;
        return append(new GameEvent(GameEvent.Type.POSITION_REPLACED, null, position, Instant.now()));
    }

    private Game append(GameEvent event) {
        List<GameEvent> events = new ArrayList<>(history);
        events.add(event);
        return new Game(id, initialPosition, events, createdAt);
    }

    @Override
    public Iterator<Position> iterator() {
        return positions().iterator();
    }
}
