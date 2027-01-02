package software.ulpgc.players.infrastructure.adapters.persistence;

import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;
import software.ulpgc.players.architecture.application.domain.DuplicateUsernameException;
import software.ulpgc.players.architecture.application.model.*;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

final class AccountSql {
    void insert(Connection connection, Account account, String playerId) throws SQLException {
        String sql = "INSERT INTO accounts (id, username, password_hash, player_id) VALUES (?, ?, ?, ?)";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, account.identity().id());
            statement.setString(2, account.identity().username().value());
            statement.setString(3, account.passwordHash());
            statement.setString(4, playerId);
            statement.executeUpdate();
        } catch (SQLiteException exception) {
            if (exception.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE) throw new DuplicateUsernameException();
            throw exception;
        }
    }

    Optional<Account> findByUsername(Connection connection, Username username) throws SQLException {
        return find(connection, "username", username.value());
    }

    Optional<Account> findById(Connection connection, String id) throws SQLException {
        return find(connection, "id", id);
    }

    private Optional<Account> find(Connection connection, String column, String value) throws SQLException {
        String sql = "SELECT id, username, password_hash FROM accounts WHERE " + column + " = ? COLLATE BINARY";
        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                var identity = new Identity(rows.getString("id"), new Username(rows.getString("username")));
                return Optional.of(new Account(identity, rows.getString("password_hash")));
            }
        }
    }
}
