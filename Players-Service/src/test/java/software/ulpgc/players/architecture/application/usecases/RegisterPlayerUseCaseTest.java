package software.ulpgc.players.architecture.application.usecases;

import org.junit.jupiter.api.Test;
import software.ulpgc.players.architecture.application.domain.DuplicatePlayerNameException;
import software.ulpgc.players.architecture.application.domain.DuplicateUsernameException;
import software.ulpgc.players.architecture.application.model.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class RegisterPlayerUseCaseTest {
    private static final String PASSWORD = " Una frase de prueba ♟ ";

    @Test
    void createsAccountAndProfileThroughOnePortWithSeparateIdentities() {
        var account = new AtomicReference<Account>();
        var player = new AtomicReference<Player>();
        var register = new RegisterPlayerUseCase((a, p) -> { account.set(a); player.set(p); },
                password -> { assertEquals(PASSWORD, password); return "stored-hash"; }, () -> "account-1", () -> "player-1");
        var result = register.execute(new RegisterPlayerUseCase.Input(" Ana ", PASSWORD));
        assertTrue(result.succeeded());
        assertEquals(new Identity("account-1", new Username("Ana")), result.identity());
        assertEquals("stored-hash", account.get().passwordHash());
        assertEquals("player-1", player.get().id());
        assertEquals("Ana", player.get().name().value());
        assertEquals(1000, player.get().elo());
    }

    @Test
    void invalidInputNeverCallsThePorts() {
        var register = new RegisterPlayerUseCase((a, p) -> fail("Must validate first"),
                password -> { fail("Must not hash"); return null; }, () -> fail("Must not create account ID"), () -> fail("Must not create player ID"));
        assertEquals(AccountCreationError.INVALID_INPUT, register.execute(null).error());
        for (String password : new String[]{null, "", " ".repeat(12), "x".repeat(11), "😀".repeat(11), "x".repeat(129)}) {
            assertEquals(AccountCreationError.INVALID_INPUT, register.execute(new RegisterPlayerUseCase.Input("Ana", password)).error());
        }
        for (String name : new String[]{null, "", " ", "Ana\n", "x".repeat(51)}) {
            assertEquals(AccountCreationError.INVALID_INPUT, register.execute(new RegisterPlayerUseCase.Input(name, PASSWORD)).error());
        }
    }

    @Test
    void namesReservedByEitherTableAreRejectedAndInternalFailuresPropagate() {
        for (RuntimeException failure : new RuntimeException[]{new DuplicateUsernameException(), new DuplicatePlayerNameException()}) {
            var register = new RegisterPlayerUseCase((a, p) -> { throw failure; }, p -> "hash", () -> "account", () -> "player");
            assertEquals(AccountCreationError.USERNAME_ALREADY_EXISTS, register.execute(new RegisterPlayerUseCase.Input("Ana", PASSWORD)).error());
        }
        var failure = new IllegalStateException("storage failure");
        var register = new RegisterPlayerUseCase((a, p) -> { throw failure; }, p -> "hash", () -> "account", () -> "player");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> register.execute(new RegisterPlayerUseCase.Input("Ana", PASSWORD))));
    }

    @Test
    void passwordBoundsCountUnicodeCharactersAndCredentialsAreRedacted() {
        assertEquals("😀".repeat(12), new NewPassword("😀".repeat(12)).value());
        assertEquals(128, new NewPassword("😀".repeat(128)).value().codePointCount(0, 256));
        assertThrows(IllegalArgumentException.class, () -> new NewPassword("😀".repeat(11)));
        assertThrows(IllegalArgumentException.class, () -> new NewPassword("😀".repeat(129)));
        assertEquals(PASSWORD, new NewPassword(PASSWORD).value());
        assertFalse(new RegisterPlayerUseCase.Input("Ana", PASSWORD).toString().contains(PASSWORD));
        assertFalse(new NewPassword(PASSWORD).toString().contains(PASSWORD));
    }
}
