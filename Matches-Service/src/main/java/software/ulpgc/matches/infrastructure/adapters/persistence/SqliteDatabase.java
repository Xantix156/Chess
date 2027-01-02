package software.ulpgc.matches.infrastructure.adapters.persistence;

import org.sqlite.SQLiteConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

final class SqliteDatabase {
    private final Path path;

    SqliteDatabase(Path path) {
        this.path = path.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.path.getParent());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    <T> T execute(SqlOperation<T> operation) {
        var config = new SQLiteConfig();
        config.setBusyTimeout(5000);
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        config.enforceForeignKeys(true);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + path, config.toProperties())) {
            return operation.execute(connection);
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not access the matches database", exception);
        }
    }

    <T> T transaction(SqlOperation<T> operation) {
        return execute(connection -> {
            connection.setAutoCommit(false);
            try {
                T result = operation.execute(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        });
    }

    @FunctionalInterface
    interface SqlOperation<T> { T execute(Connection connection) throws SQLException; }
}
