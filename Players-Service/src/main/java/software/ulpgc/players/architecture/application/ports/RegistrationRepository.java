package software.ulpgc.players.architecture.application.ports;

import software.ulpgc.players.architecture.application.model.Account;
import software.ulpgc.players.architecture.application.model.Player;

@FunctionalInterface
public interface RegistrationRepository {
    void register(Account account, Player player);
}
