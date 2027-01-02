package software.ulpgc.players.support;

import com.password4j.Argon2Function;
import com.password4j.Password;
import com.password4j.types.Argon2;
import software.ulpgc.players.architecture.application.model.Account;
import software.ulpgc.players.architecture.application.model.Identity;
import software.ulpgc.players.architecture.application.model.Username;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class AccountFixtures {
    public static final String PASSWORD = " Una contraseña de prueba ♟ ";
    public static final String HASH = hash(PASSWORD);
    public static final Account ANA = new Account(new Identity("account-1", new Username("Ana")), HASH);

    private AccountFixtures() {}

    public static String hash(String password) {
        var function = Argon2Function.getInstance(19456, 2, 1, 32, Argon2.ID, 19);
        return Password.hash(password).addRandomSalt(16).with(function).getResult();
    }

    public static void insert(Path database, Account account) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.prepareStatement("INSERT OR IGNORE INTO players (id, name, date, elo) VALUES (?, ?, ?, 1000)")) {
            statement.setString(1, account.identity().id());
            statement.setString(2, account.identity().username().value());
            statement.setString(3, java.time.Instant.now().toString());
            statement.executeUpdate();
        }
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.prepareStatement("INSERT INTO accounts (id, username, password_hash, player_id) VALUES (?, ?, ?, ?)")) {
            statement.setString(1, account.identity().id());
            statement.setString(2, account.identity().username().value());
            statement.setString(3, account.passwordHash());
            statement.setString(4, account.identity().id());
            statement.executeUpdate();
        }
    }

    public static void execute(Path database, String sql) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
             var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
