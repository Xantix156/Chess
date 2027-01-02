package software.ulpgc.players.architecture.application.usecases;

import software.ulpgc.players.architecture.application.domain.DuplicatePlayerNameException;
import software.ulpgc.players.architecture.application.domain.DuplicateUsernameException;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.ports.*;

public final class RegisterPlayerUseCase {
    public record Input(String username, String password) {
    }

    private final RegistrationRepository registrations;
    private final PasswordHasher passwords;
    private final AccountIdGenerator accounts;
    private final PlayerIdGenerator players;

    public RegisterPlayerUseCase(RegistrationRepository registrations, PasswordHasher passwords,
                                 AccountIdGenerator accounts, PlayerIdGenerator players) {
        this.registrations = registrations;
        this.passwords = passwords;
        this.accounts = accounts;
        this.players = players;
    }

    public AccountCreationResult execute(Input input) {
        if (input == null) return AccountCreationResult.failure(AccountCreationError.INVALID_INPUT);
        Username username;
        NewPassword password;
        try {
            username = new Username(input.username());
            password = new NewPassword(input.password());
        } catch (IllegalArgumentException exception) {
            return AccountCreationResult.failure(AccountCreationError.INVALID_INPUT);
        }
        return register(username, password);
    }

    private AccountCreationResult register(Username username, NewPassword password) {
        var account = new Account(new Identity(accounts.next(), username), passwords.hash(password.value()));
        var player = new Player(players.next(), new PlayerName(username.value()));
        try {
            registrations.register(account, player);
            return AccountCreationResult.success(account.identity());
        } catch (DuplicateUsernameException | DuplicatePlayerNameException exception) {
            return AccountCreationResult.failure(AccountCreationError.USERNAME_ALREADY_EXISTS);
        }
    }
}
