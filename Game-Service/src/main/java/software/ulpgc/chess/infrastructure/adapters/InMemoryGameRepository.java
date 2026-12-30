package software.ulpgc.chess.infrastructure.adapters;

import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.ports.GameRepository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

public class InMemoryGameRepository implements GameRepository {
    private final Map<String, Game> games = new ConcurrentHashMap<>();

    @Override
    public void save(Game game) {
        games.put(game.id(), game);
    }

    @Override
    public Optional<Game> findById(String id) {
        return Optional.ofNullable(games.get(id));
    }

    @Override
    public Optional<Game> update(String id, UnaryOperator<Game> change) {
        return Optional.ofNullable(games.computeIfPresent(id, (key, current) -> change.apply(current)));
    }
}
