package software.ulpgc.players.support;

import software.ulpgc.players.architecture.application.model.Player;
import software.ulpgc.players.architecture.application.ports.PlayerRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

public final class PlayerRepositoryStub implements PlayerRepository {
    private final Map<String, Player> players = new HashMap<>();

    @Override
    public void save(Player player) {
        players.put(player.id(), player);
    }

    @Override
    public Optional<Player> findById(String id) {
        return Optional.ofNullable(players.get(id));
    }

    @Override
    public Optional<Player> update(String id, UnaryOperator<Player> change) {
        Optional<Player> result = findById(id).map(change);
        result.ifPresent(this::save);
        return result;
    }
}
