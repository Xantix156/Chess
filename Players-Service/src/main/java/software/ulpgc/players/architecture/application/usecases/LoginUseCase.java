package software.ulpgc.players.architecture.application.usecases;

import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.ports.AccountRepository;
import software.ulpgc.players.architecture.application.ports.PasswordVerifier;

public class LoginUseCase {
    public record Input(String username, String password) {
    }

    private final AccountRepository accounts;
    private final PasswordVerifier passwords;

    public LoginUseCase(AccountRepository accounts, PasswordVerifier passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    public AuthenticationResult execute(Input input) {
        if (input == null || input.password() == null || input.password().isEmpty()) {
            return AuthenticationResult.failure(AuthenticationError.INVALID_INPUT);
        }
        Username username;
        try {
            username = new Username(input.username());
        } catch (IllegalArgumentException exception) {
            return AuthenticationResult.failure(AuthenticationError.INVALID_INPUT);
        }
        return authenticate(username, input.password());
    }

    private AuthenticationResult authenticate(Username username, String password) {
        var account = accounts.findByUsername(username);
        boolean verified = passwords.matches(password, account.map(Account::passwordHash).orElse(null));
        return account.filter(found -> verified)
                .map(found -> AuthenticationResult.success(found.identity()))
                .orElseGet(() -> AuthenticationResult.failure(AuthenticationError.INVALID_CREDENTIALS));
    }
}
