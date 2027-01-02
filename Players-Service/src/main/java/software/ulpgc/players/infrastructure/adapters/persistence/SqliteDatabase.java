package software.ulpgc.players.infrastructure.adapters.persistence;

import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;
import software.ulpgc.players.architecture.application.domain.DuplicatePlayerNameException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class SqliteDatabase {
    private final Path path;

    public SqliteDatabase(Path path) {
        this.path = path.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.path.getParent());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public static SqliteDatabase open(Path path) {
        var database = new SqliteDatabase(path);
        new SqlitePlayerSchema().initialize(database);
        new SqliteAccountSchema().initialize(database);
        return database;
    }

    <T> T execute(SqlOperation<T> operation) {
        try (Connection connection = open()) {
            return operation.execute(connection);
        } catch (SQLException exception) {
            throw failure(exception);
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
                rollback(connection, exception);
                throw exception;
            }
        });
    }

    private Connection open() throws SQLException {
        var config = new SQLiteConfig();
        config.setBusyTimeout(5000);
        config.enforceForeignKeys(true);
        config.setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE);
        return DriverManager.getConnection("jdbc:sqlite:" + path, config.toProperties());
    }

    private void rollback(Connection connection, Exception failure) {
        try {
            connection.rollback();
        } catch (SQLException exception) {
            failure.addSuppressed(exception);
        }
    }

    private RuntimeException failure(SQLException exception) {
        if (exception instanceof SQLiteException sqlite
                && sqlite.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE) {
            return new DuplicatePlayerNameException();
        }
        return new IllegalStateException("Could not access the players database", exception);
    }

    @FunctionalInterface
    interface SqlOperation<T> { T execute(Connection connection) throws SQLException; }
}
