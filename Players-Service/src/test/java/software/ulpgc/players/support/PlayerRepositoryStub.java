package software.ulpgc.players.support;

import software.ulpgc.players.architecture.application.model.Player;
import software.ulpgc.players.architecture.application.model.PlayerName;
import software.ulpgc.players.architecture.application.domain.DuplicatePlayerNameException;
import software.ulpgc.players.architecture.application.ports.PlayerRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

public final class PlayerRepositoryStub implements PlayerRepository {
    private final Map<String, Player> players = new HashMap<>();

    @Override
    public void save(Player player) {
        if (players.containsKey(player.id())) throw new IllegalStateException("Duplicate identifier");
        requireAvailableName(player);
        players.put(player.id(), player);
    }

    @Override
    public Optional<Player> findById(String id) {
        return Optional.ofNullable(players.get(id));
    }

    @Override
    public Optional<Player> findByName(PlayerName name) {
        return players.values().stream().filter(player -> player.name().equals(name)).findFirst();
    }

    @Override
    public Optional<Player> update(String id, UnaryOperator<Player> change) {
        Optional<Player> result = findById(id).map(change);
        result.ifPresent(player -> { requireAvailableName(player); players.put(id, player); });
        return result;
    }

    private void requireAvailableName(Player player) {
        if (findByName(player.name()).filter(current -> !current.id().equals(player.id())).isPresent()) {
            throw new DuplicatePlayerNameException();
        }
    }
}
