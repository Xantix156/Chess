package software.ulpgc.authentication.infrastructure.adapters.persistence;

import software.ulpgc.authentication.architecture.application.model.Account;
import software.ulpgc.authentication.architecture.application.model.Username;
import software.ulpgc.authentication.architecture.application.ports.AccountRepository;
import java.nio.file.Path;
import java.util.Optional;

public final class SqliteAccountRepository implements AccountRepository {
    private final SqliteDatabase database;
    private final AccountSql accounts = new AccountSql();

    private SqliteAccountRepository(SqliteDatabase database) {
        this.database = database;
    }

    public static SqliteAccountRepository open(Path path) {
        var database = new SqliteDatabase(path);
        new SqliteAccountSchema().initialize(database);
        return new SqliteAccountRepository(database);
    }

    @Override
    public Optional<Account> findByUsername(Username username) {
        return database.execute(connection -> accounts.findByUsername(connection, username));
    }
}
