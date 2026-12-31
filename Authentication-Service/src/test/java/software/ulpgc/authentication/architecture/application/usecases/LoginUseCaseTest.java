package software.ulpgc.authentication.architecture.application.usecases;

import org.junit.jupiter.api.Test;
import software.ulpgc.authentication.architecture.application.model.*;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;

class LoginUseCaseTest {
    private final Identity identity = new Identity("account-1", new Username("Ana"));
    private final Account account = new Account(identity, "stored-test-hash");

    @Test
    void delegatesVerificationAndReturnsOnlyTheIdentity() {
        var login = new LoginUseCase(username -> {
            assertEquals(identity.username(), username);
            return Optional.of(account);
        }, (password, hash) -> {
            assertEquals(" Example Password ", password);
            assertEquals(account.passwordHash(), hash);
            return true;
        });
        var result = login.execute(new LoginUseCase.Input(" Ana ", " Example Password "));
        assertTrue(result.succeeded());
        assertEquals(identity, result.identity());
        assertFalse(result.toString().contains(account.passwordHash()));
        assertFalse(result.toString().contains("Example Password"));
    }

    @Test
    void unknownAccountsAndWrongPasswordsReturnTheSameError() {
        var wrongPassword = new LoginUseCase(username -> Optional.of(account), (password, hash) -> false);
        var missingAccount = new LoginUseCase(username -> Optional.empty(), (password, hash) -> {
            fail("Cannot verify a missing account hash");
            return false;
        });
        var input = new LoginUseCase.Input("Ana", "Example Password");
        var wrong = wrongPassword.execute(input);
        var missing = missingAccount.execute(input);
        assertEquals(AuthenticationError.INVALID_CREDENTIALS, wrong.error());
        assertEquals(wrong, missing);
        assertNull(wrong.identity());
    }

    @Test
    void invalidInputsAreRejectedBeforeCallingThePorts() {
        var login = unusedPorts();
        assertEquals(AuthenticationError.INVALID_INPUT, login.execute(null).error());
        for (String username : new String[]{null, "", " ", "Ana\n", "a".repeat(51)}) {
            assertEquals(AuthenticationError.INVALID_INPUT,
                    login.execute(new LoginUseCase.Input(username, "Example Password")).error());
        }
        for (String password : new String[]{null, ""}) {
            assertEquals(AuthenticationError.INVALID_INPUT,
                    login.execute(new LoginUseCase.Input("Ana", password)).error());
        }
    }

    @Test
    void repositoryFailuresBecomeErrorsWithoutAnAuthenticatedIdentity() {
        var login = new LoginUseCase(username -> { throw new IllegalStateException("private storage details"); },
                (password, hash) -> { fail("Must not verify after a repository failure"); return false; });
        var result = login.execute(new LoginUseCase.Input("Ana", "Example Password"));
        assertEquals(AuthenticationError.INTERNAL_ERROR, result.error());
        assertNull(result.identity());
        assertFalse(result.toString().contains("private storage details"));
    }

    @Test
    void verifierFailuresBecomeErrorsWithoutAnAuthenticatedIdentity() {
        var login = new LoginUseCase(username -> Optional.of(account),
                (password, hash) -> { throw new IllegalStateException("private verifier details"); });
        var result = login.execute(new LoginUseCase.Input("Ana", "Example Password"));
        assertEquals(AuthenticationError.INTERNAL_ERROR, result.error());
        assertNull(result.identity());
        assertFalse(result.toString().contains("private verifier details"));
    }

    @Test
    void credentialsAreNotIncludedWhenPrintingTheInput() {
        var input = new LoginUseCase.Input("Ana", "Example Password");
        assertEquals("Example Password", input.password());
        assertFalse(input.toString().contains(input.password()));
    }

    private LoginUseCase unusedPorts() {
        return new LoginUseCase(username -> { fail("Must validate before reading accounts"); return Optional.empty(); },
                (password, hash) -> { fail("Must validate before checking passwords"); return false; });
    }
}
