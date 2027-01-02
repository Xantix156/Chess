package software.ulpgc.players.infrastructure.adapters.persistence;

import software.ulpgc.players.architecture.application.model.*;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

final class LegacyAccountImporter {
    private final AccountSql accounts = new AccountSql();
    private final PlayerSql players = new PlayerSql();

    void copy(Connection destination, Account account) throws SQLException {
        var existing = accounts.findById(destination, account.identity().id());
        if (existing.isPresent()) {
            if (!existing.get().equals(account)) throw conflict();
            return;
        }
        if (accounts.findByUsername(destination, account.identity().username()).isPresent()) throw conflict();
        var name = new PlayerName(account.identity().username().value());
        var found = players.findByName(destination, name);
        Player player = found.orElseGet(() -> new Player(UUID.randomUUID().toString(), name));
        if (found.isEmpty()) players.insert(destination, player);
        accounts.insert(destination, account, player.id());
    }

    private IllegalStateException conflict() {
        return new IllegalStateException("Legacy accounts conflict with the unified database; no accounts were overwritten");
    }
}
