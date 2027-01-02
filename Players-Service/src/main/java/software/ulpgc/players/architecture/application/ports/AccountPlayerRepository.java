package software.ulpgc.players.architecture.application.ports;

import software.ulpgc.players.architecture.application.model.Player;
import java.util.Optional;

@FunctionalInterface
public interface AccountPlayerRepository {
    Optional<Player> findByAccountId(String accountId);
}
