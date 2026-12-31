package software.ulpgc.authentication.architecture.application.usecases;

import software.ulpgc.authentication.architecture.application.Operation;
import software.ulpgc.authentication.architecture.application.model.*;
import software.ulpgc.authentication.architecture.application.ports.AccountRepository;
import software.ulpgc.authentication.architecture.application.ports.PasswordVerifier;

public class LoginUseCase implements Operation<LoginUseCase.Input, AuthenticationResult> {
    public record Input(String username, String password) {
        @Override public String toString() { return "LoginInput[credentials=<redacted>]"; }
    }

    private final AccountRepository accounts;
    private final PasswordVerifier passwords;

    public LoginUseCase(AccountRepository accounts, PasswordVerifier passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    @Override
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
        try {
            return accounts.findByUsername(username)
                    .filter(account -> passwords.matches(password, account.passwordHash()))
                    .map(account -> AuthenticationResult.success(account.identity()))
                    .orElseGet(() -> AuthenticationResult.failure(AuthenticationError.INVALID_CREDENTIALS));
        } catch (RuntimeException exception) {
            return AuthenticationResult.failure(AuthenticationError.INTERNAL_ERROR);
        }
    }
}
