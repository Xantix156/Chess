package software.ulpgc.authentication.architecture.application.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class AuthenticationModelTest {
    private final Identity identity = new Identity("account-1", new Username("Ana"));

    @Test
    void normalizesUsernameWithoutChangingCaseOrUnicode() {
        assertEquals("José ♟", new Username("  José ♟  ").value());
        assertEquals("😀".repeat(50), new Username("😀".repeat(50)).value());
        assertNotEquals(new Username("Ana"), new Username("ana"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "Ana\n", "Ana\tMaría"})
    void rejectsUnreadableUsernames(String value) {
        assertThrows(IllegalArgumentException.class, () -> new Username(value));
    }

    @Test
    void limitsUsernameLengthByUnicodeCharacters() {
        assertThrows(IllegalArgumentException.class, () -> new Username("😀".repeat(51)));
    }

    @Test
    void accountsRequireAnIdentityAndAStoredHash() {
        assertThrows(IllegalArgumentException.class, () -> new Identity(" ", new Username("Ana")));
        assertThrows(NullPointerException.class, () -> new Identity("account-1", null));
        assertThrows(NullPointerException.class, () -> new Account(null, "stored-test-hash"));
        for (String hash : new String[]{null, "", " "}) {
            assertThrows(IllegalArgumentException.class, () -> new Account(identity, hash));
        }
    }

    @Test
    void printingAnAccountDoesNotExposeTheStoredHash() {
        String hash = "stored-test-hash";
        var account = new Account(identity, hash);
        assertEquals(hash, account.passwordHash());
        assertFalse(account.toString().contains(hash));
    }

    @Test
    void resultsContainEitherAnIdentityOrAnError() {
        var success = AuthenticationResult.success(identity);
        assertTrue(success.succeeded());
        assertEquals(identity, success.identity());
        assertNull(success.error());
        var failure = AuthenticationResult.failure(AuthenticationError.INVALID_CREDENTIALS);
        assertFalse(failure.succeeded());
        assertNull(failure.identity());
        assertThrows(IllegalArgumentException.class, () -> new AuthenticationResult(null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new AuthenticationResult(identity, AuthenticationError.INVALID_CREDENTIALS));
    }
}
