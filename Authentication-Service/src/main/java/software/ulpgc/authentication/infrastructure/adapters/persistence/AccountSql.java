package software.ulpgc.authentication.infrastructure.adapters.persistence;

import software.ulpgc.authentication.architecture.application.model.Account;
import software.ulpgc.authentication.architecture.application.model.Identity;
import software.ulpgc.authentication.architecture.application.model.Username;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

final class AccountSql {
    Optional<Account> findByUsername(Connection connection, Username username) throws SQLException {
        String sql = "SELECT id, username, password_hash FROM accounts WHERE username = ? COLLATE BINARY";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, username.value());
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(account(rows)) : Optional.empty();
            }
        }
    }

    private Account account(ResultSet rows) throws SQLException {
        var identity = new Identity(rows.getString("id"), new Username(rows.getString("username")));
        return new Account(identity, rows.getString("password_hash"));
    }
}
