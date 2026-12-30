package software.ulpgc.players.architecture.application.ports;

import software.ulpgc.players.architecture.application.model.Player;
import java.util.Optional;
import java.util.function.UnaryOperator;

public interface PlayerRepository {
    void save(Player player);
    Optional<Player> findById(String id);
    Optional<Player> update(String id, UnaryOperator<Player> change);
}
