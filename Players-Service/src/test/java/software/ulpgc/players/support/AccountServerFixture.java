package software.ulpgc.players.support;

import software.ulpgc.players.architecture.application.usecases.*;
import software.ulpgc.players.infrastructure.adapters.*;
import software.ulpgc.players.infrastructure.adapters.persistence.*;
import java.nio.file.Path;
import java.util.List;

public final class AccountServerFixture {
    public static PlayerHttpServer server(Path path) {
        var accounts = SqliteAccountRepository.open(path);
        return server(path, new LoginUseCase(accounts, new Argon2PasswordVerifier()));
    }

    public static PlayerHttpServer server(Path path, LoginUseCase login) {
        var database = SqliteDatabase.open(path);
        var players = new SqlitePlayerRepository(database);
        var register = new RegisterPlayerUseCase(new SqliteRegistrationRepository(database), new Argon2PasswordHasher(),
                new UuidAccountIdGenerator(), new UuidPlayerIdGenerator());
        return new PlayerHttpServer(new CreatePlayerUseCase(players, new UuidPlayerIdGenerator()),
                new GetPlayerUseCase(players), new UpdatePlayerUseCase(players), new FindPlayerByNameUseCase(players),
                new AccountHttpRoutes(login, register, new GetAccountPlayerUseCase(new SqliteAccountPlayerRepository(database)), List.of("http://127.0.0.1:7070")));
    }
}
