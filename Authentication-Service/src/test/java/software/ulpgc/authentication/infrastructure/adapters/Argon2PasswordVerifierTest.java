package software.ulpgc.authentication.infrastructure.adapters;

import com.password4j.Argon2Function;
import com.password4j.Password;
import com.password4j.types.Argon2;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.authentication.support.AccountFixtures.*;

class Argon2PasswordVerifierTest {
    private final Argon2PasswordVerifier verifier = new Argon2PasswordVerifier();

    @Test
    void acceptsTheOriginalPasswordAndRejectsAnIncorrectOne() {
        assertTrue(verifier.matches(PASSWORD, HASH));
        assertFalse(verifier.matches("Otra contraseña de prueba", HASH));
    }

    @Test
    void preservesWhitespaceAndUnicodeCharacters() {
        assertTrue(verifier.matches(PASSWORD, HASH));
        assertFalse(verifier.matches(PASSWORD.strip(), HASH));
        assertFalse(verifier.matches(PASSWORD.replace("ñ", "n"), HASH));
    }

    @Test
    void checksTheEntirePasswordBeyondSeventyTwoBytes() {
        String password = "♟".repeat(80) + " final";
        String hash = hash(password);
        assertTrue(verifier.matches(password, hash));
        assertFalse(verifier.matches(password + "!", hash));
    }

    @Test
    void acceptsDifferentSaltsForTheSamePassword() {
        String anotherHash = hash(PASSWORD);
        assertNotEquals(HASH, anotherHash);
        assertTrue(verifier.matches(PASSWORD, anotherHash));
    }

    @Test
    void readsTheParametersFromEachStoredHash() {
        var function = Argon2Function.getInstance(32768, 3, 2, 32, Argon2.ID, 19);
        String hash = Password.hash(PASSWORD).addRandomSalt(24).with(function).getResult();
        assertTrue(verifier.matches(PASSWORD, hash));
        assertFalse(verifier.matches("incorrect password", hash));
    }

    @Test
    void rejectsAbsentOrEmptyPasswords() {
        assertFalse(verifier.matches(null, HASH));
        assertFalse(verifier.matches("", HASH));
    }

    @Test
    void reportsUnsupportedOrDamagedStoredHashes() {
        for (String hash : new String[]{"", "plaintext", "$2b$12$unsupported", "$argon2i$unsupported"}) {
            assertThrows(IllegalArgumentException.class, () -> verifier.matches(PASSWORD, hash));
        }
        assertThrows(RuntimeException.class, () -> verifier.matches(PASSWORD, "$argon2id$damaged"));
    }

    @Test
    void performsVerificationButNeverAcceptsAMissingAccount() {
        assertFalse(verifier.matches(PASSWORD, null));
    }
}
