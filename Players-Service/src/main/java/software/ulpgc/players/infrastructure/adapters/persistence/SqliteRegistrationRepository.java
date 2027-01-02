package software.ulpgc.players.infrastructure.adapters.persistence;

import software.ulpgc.players.architecture.application.model.Account;
import software.ulpgc.players.architecture.application.model.Player;
import software.ulpgc.players.architecture.application.ports.RegistrationRepository;

public final class SqliteRegistrationRepository implements RegistrationRepository {
    private final SqliteDatabase database;
    private final PlayerSql players = new PlayerSql();
    private final AccountSql accounts = new AccountSql();

    public SqliteRegistrationRepository(SqliteDatabase database) { this.database = database; }

    @Override
    public void register(Account account, Player player) {
        database.transaction(connection -> {
            players.insert(connection, player);
            accounts.insert(connection, account, player.id());
            return null;
        });
    }
}
