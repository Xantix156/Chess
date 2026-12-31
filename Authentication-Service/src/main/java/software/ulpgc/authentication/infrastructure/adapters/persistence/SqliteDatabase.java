package software.ulpgc.authentication.infrastructure.adapters.persistence;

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
        try (Connection connection = open()) {
            return operation.execute(connection);
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not access the authentication database", exception);
        }
    }

    private Connection open() throws SQLException {
        var config = new SQLiteConfig();
        config.setBusyTimeout(5000);
        return DriverManager.getConnection("jdbc:sqlite:" + path, config.toProperties());
    }

    @FunctionalInterface
    interface SqlOperation<T> { T execute(Connection connection) throws SQLException; }
}
