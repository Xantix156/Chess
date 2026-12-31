package software.ulpgc.authentication.infrastructure.adapters.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.authentication.architecture.application.model.Account;
import software.ulpgc.authentication.architecture.application.model.Identity;
import software.ulpgc.authentication.architecture.application.model.Username;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;
import static software.ulpgc.authentication.support.AccountFixtures.*;

class SqliteAccountRepositoryTest {
    @TempDir Path directory;

    @Test
    void createsAnEmptyDatabaseAndFindsAccountsAfterReopening() throws Exception {
        Path database = directory.resolve("nested/authentication.db");
        var repository = SqliteAccountRepository.open(database);
        assertTrue(Files.isRegularFile(database));
        assertTrue(repository.findByUsername(ANA.identity().username()).isEmpty());
        insert(database, ANA);
        var reopened = SqliteAccountRepository.open(database);
        assertEquals(ANA, reopened.findByUsername(ANA.identity().username()).orElseThrow());
    }

    @Test
    void preservesCaseAccentsNumericNamesAndSqlCharacters() throws Exception {
        Path database = directory.resolve("authentication.db");
        var repository = SqliteAccountRepository.open(database);
        String[] names = {"Ana", "ana", "José", "Jose", "001", "用户", "O'Neil", "' OR 1=1 --"};
        for (int i = 0; i < names.length; i++) {
            var account = new Account(new Identity("account-" + i, new Username(names[i])), HASH);
            insert(database, account);
            assertEquals(account, repository.findByUsername(new Username(names[i])).orElseThrow());
        }
        assertTrue(repository.findByUsername(new Username("ANA")).isEmpty());
        assertTrue(repository.findByUsername(new Username("' OR '1'='1")).isEmpty());
    }

    @Test
    void enforcesUniqueNamesAndIdentifiers() throws Exception {
        Path database = directory.resolve("authentication.db");
        SqliteAccountRepository.open(database);
        insert(database, ANA);
        var sameName = new Account(new Identity("account-2", new Username("Ana")), HASH);
        var sameId = new Account(new Identity("account-1", new Username("Luis")), HASH);
        assertThrows(SQLException.class, () -> insert(database, sameName));
        assertThrows(SQLException.class, () -> insert(database, sameId));
    }

    @Test
    void rejectsEmptyOrMissingColumnsWhenInserting() {
        Path database = directory.resolve("authentication.db");
        SqliteAccountRepository.open(database);
        for (String row : new String[]{"NULL, 'Ana', 'hash'", "'a', NULL, 'hash'", "'a', 'Ana', NULL",
                "'', 'Ana', 'hash'", "'a', '', 'hash'", "'a', 'Ana', ''"}) {
            assertThrows(SQLException.class,
                    () -> execute(database, "INSERT INTO accounts (id, username, password_hash) VALUES (" + row + ")"));
        }
    }

    @Test
    void rejectsAnIncompatibleSchemaWithoutDeletingExistingRows() throws Exception {
        Path database = directory.resolve("old.db");
        execute(database, "CREATE TABLE accounts (id TEXT PRIMARY KEY, username TEXT)");
        execute(database, "INSERT INTO accounts VALUES ('existing', 'Ana')");
        assertThrows(IllegalStateException.class, () -> SqliteAccountRepository.open(database));
        assertThrows(SQLException.class, () -> execute(database, "INSERT INTO accounts VALUES ('existing', 'Luis')"));
    }

    @Test
    void rejectsIncompatibleColumnTypesAndCorruptFiles() throws Exception {
        Path wrongTypes = directory.resolve("wrong-types.db");
        execute(wrongTypes, "CREATE TABLE accounts (id INTEGER, username TEXT, password_hash TEXT)");
        assertThrows(IllegalStateException.class, () -> SqliteAccountRepository.open(wrongTypes));
        Path corrupt = directory.resolve("corrupt.db");
        Files.writeString(corrupt, "This is not a SQLite database");
        assertThrows(IllegalStateException.class, () -> SqliteAccountRepository.open(corrupt));
    }

    @Test
    void reportsStorageFailuresInsteadOfPretendingTheAccountIsMissing() throws Exception {
        Path database = directory.resolve("authentication.db");
        var repository = SqliteAccountRepository.open(database);
        execute(database, "DROP TABLE accounts");
        assertThrows(IllegalStateException.class, () -> repository.findByUsername(new Username("Ana")));
        assertThrows(java.io.UncheckedIOException.class,
                () -> SqliteAccountRepository.open(database.resolve("child.db")));
    }
}
