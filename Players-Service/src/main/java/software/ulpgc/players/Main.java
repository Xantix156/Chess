package software.ulpgc.players;

import software.ulpgc.players.architecture.application.ports.PlayerRepository;
import software.ulpgc.players.architecture.application.usecases.*;
import software.ulpgc.players.infrastructure.adapters.*;
import software.ulpgc.players.infrastructure.adapters.persistence.*;

public class Main {
    public static void main(String[] args) {
        var configuration = PlayersConfiguration.load();
        var database = PlayersDatabase.open(configuration.database(), configuration.legacyAccounts());
        var server = server(new SqlitePlayerRepository(database), accounts(database, configuration),
                new RatingHttpRoutes(new AwardRatingUseCase(new SqliteRatingRepository(database))));
        server.start(configuration.host(), configuration.port());
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
    }

    private static AccountHttpRoutes accounts(SqliteDatabase database, PlayersConfiguration configuration) {
        var login = new LoginUseCase(new SqliteAccountRepository(database), new Argon2PasswordVerifier());
        var register = new RegisterPlayerUseCase(new SqliteRegistrationRepository(database), new Argon2PasswordHasher(),
                new UuidAccountIdGenerator(), new UuidPlayerIdGenerator());
        return new AccountHttpRoutes(login, register, new GetAccountPlayerUseCase(new SqliteAccountPlayerRepository(database)), configuration.origins());
    }

    private static PlayerHttpServer server(PlayerRepository repository, AccountHttpRoutes accounts, RatingHttpRoutes ratings) {
        return new PlayerHttpServer(new CreatePlayerUseCase(repository, new UuidPlayerIdGenerator()),
                new GetPlayerUseCase(repository), new UpdatePlayerUseCase(repository), new FindPlayerByNameUseCase(repository), accounts, ratings);
    }
}
