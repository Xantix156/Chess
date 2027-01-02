package software.ulpgc.players.infrastructure.adapters.persistence;

import software.ulpgc.players.architecture.application.model.Account;
import software.ulpgc.players.architecture.application.model.Username;
import software.ulpgc.players.architecture.application.ports.AccountRepository;
import java.nio.file.Path;
import java.util.Optional;

public final class SqliteAccountRepository implements AccountRepository {
    private final SqliteDatabase database;
    private final AccountSql accounts = new AccountSql();

    public SqliteAccountRepository(SqliteDatabase database) { this.database = database; }

    public static SqliteAccountRepository open(Path path) {
        return new SqliteAccountRepository(SqliteDatabase.open(path));
    }

    @Override
    public Optional<Account> findByUsername(Username username) {
        return database.execute(connection -> accounts.findByUsername(connection, username));
    }
}
