package software.ulpgc.players.infrastructure.adapters;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.players.architecture.application.model.Account;
import software.ulpgc.players.architecture.application.model.AuthenticationError;
import software.ulpgc.players.architecture.application.usecases.LoginUseCase;
import software.ulpgc.players.infrastructure.adapters.persistence.SqliteAccountRepository;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.players.support.AccountFixtures.*;

class SqliteLoginTest {
    @TempDir Path directory;

    @Test
    void authenticatesAnAccountLoadedFromSqliteWithoutExposingCredentials() throws Exception {
        Path database = directory.resolve("authentication.db");
        var repository = SqliteAccountRepository.open(database);
        insert(database, ANA);
        var login = new LoginUseCase(repository, new Argon2PasswordVerifier());
        var result = login.execute(new LoginUseCase.Input(" Ana ", PASSWORD));
        assertTrue(result.succeeded());
        assertEquals(ANA.identity(), result.identity());
        assertFalse(result.toString().contains(HASH));
        assertFalse(result.toString().contains(PASSWORD));
    }

    @Test
    void returnsTheSameErrorForUnknownAccountsAndIncorrectPasswords() throws Exception {
        Path database = directory.resolve("authentication.db");
        var repository = SqliteAccountRepository.open(database);
        insert(database, ANA);
        var login = new LoginUseCase(repository, new Argon2PasswordVerifier());
        var missing = login.execute(new LoginUseCase.Input("Luis", PASSWORD));
        var incorrect = login.execute(new LoginUseCase.Input("Ana", "incorrect password"));
        assertEquals(AuthenticationError.INVALID_CREDENTIALS, missing.error());
        assertEquals(missing, incorrect);
        assertNull(incorrect.identity());
    }

    @Test
    void propagatesDamagedHashFailures() throws Exception {
        Path database = directory.resolve("authentication.db");
        var repository = SqliteAccountRepository.open(database);
        String damaged = "$argon2id$damaged-private-data";
        insert(database, new Account(ANA.identity(), damaged));
        var login = new LoginUseCase(repository, new Argon2PasswordVerifier());
        assertThrows(RuntimeException.class, () -> login.execute(new LoginUseCase.Input("Ana", PASSWORD)));
    }

    @Test
    void propagatesSqlFailuresWithTheirCause() throws Exception {
        Path database = directory.resolve("authentication.db");
        var repository = SqliteAccountRepository.open(database);
        execute(database, "DROP TABLE accounts");
        var login = new LoginUseCase(repository, new Argon2PasswordVerifier());
        var failure = assertThrows(IllegalStateException.class, () -> login.execute(new LoginUseCase.Input("Ana", PASSWORD)));
        assertInstanceOf(java.sql.SQLException.class, failure.getCause());
    }
}
