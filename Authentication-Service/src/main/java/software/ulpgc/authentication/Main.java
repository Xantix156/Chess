package software.ulpgc.authentication;

import software.ulpgc.authentication.architecture.application.usecases.LoginUseCase;
import software.ulpgc.authentication.infrastructure.adapters.Argon2PasswordVerifier;
import software.ulpgc.authentication.infrastructure.adapters.AuthenticationConfiguration;
import software.ulpgc.authentication.infrastructure.adapters.AuthenticationHttpServer;
import software.ulpgc.authentication.infrastructure.adapters.persistence.SqliteAccountRepository;

public class Main {
    static void main(String[] args) {
        var configuration = AuthenticationConfiguration.load();
        start(server(configuration), configuration);
    }

    private static AuthenticationHttpServer server(AuthenticationConfiguration configuration) {
        var accounts = SqliteAccountRepository.open(configuration.database());
        return new AuthenticationHttpServer(new LoginUseCase(accounts, new Argon2PasswordVerifier()));
    }

    private static void start(AuthenticationHttpServer server, AuthenticationConfiguration configuration) {
        server.start(configuration.host(), configuration.port());
        Runtime.getRuntime().addShutdownHook(new Thread(server::close));
        System.getLogger(Main.class.getName()).log(System.Logger.Level.INFO,
                "Authentication database: " + configuration.database());
    }
}
