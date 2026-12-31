package software.ulpgc.authentication.architecture.application.ports;

import software.ulpgc.authentication.architecture.application.model.Account;
import software.ulpgc.authentication.architecture.application.model.Username;
import java.util.Optional;

@FunctionalInterface
public interface AccountRepository {
    Optional<Account> findByUsername(Username username);
}
