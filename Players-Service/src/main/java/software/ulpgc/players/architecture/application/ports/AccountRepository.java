package software.ulpgc.players.architecture.application.ports;

import software.ulpgc.players.architecture.application.model.Account;
import software.ulpgc.players.architecture.application.model.Username;
import java.util.Optional;

@FunctionalInterface
public interface AccountRepository {
    Optional<Account> findByUsername(Username username);
}
