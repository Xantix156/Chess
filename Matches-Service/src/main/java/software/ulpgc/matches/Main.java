package software.ulpgc.matches;

import software.ulpgc.matches.architecture.application.usecases.*;
import software.ulpgc.matches.infrastructure.adapters.*;
import software.ulpgc.matches.infrastructure.adapters.persistence.*;
import java.time.Clock;

public class Main {
    public static void main(String[] args) {
        var configuration = MatchesConfiguration.load();
        var matches = SqliteMatchRepository.open(configuration.database());
        var client = new ServiceHttpClient();
        var routes = routes(matches, client, configuration);
        var server = new MatchHttpServer(new CreateMatchUseCase(matches, new UuidMatchIdGenerator()), new GetMatchUseCase(matches), routes);
        server.start(configuration.host(), configuration.port());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> { server.close(); client.close(); }));
    }

    private static MatchmakingHttpRoutes routes(SqliteMatchRepository matches, ServiceHttpClient client, MatchesConfiguration configuration) {
        var queue = SqliteMatchmakingQueue.open(configuration.database());
        var find = new FindMatchUseCase(queue, new HttpPlayerDirectory(client, configuration.players()),
                new HttpGameCreator(client, configuration.games()), new UuidMatchIdGenerator(), Clock.systemUTC());
        var complete = new CompleteMatchUseCase(matches, new HttpGameOutcomeReader(client, configuration.games()), new HttpRatingGateway(client, configuration.players()));
        var progress = new MatchProgressHttpRoutes(new GetMatchParticipantsUseCase(matches, new HttpPlayerProfiles(client, configuration.players())), complete,
                new ApplyMatchActionUseCase(matches, new HttpGameActionGateway(client, configuration.games()), complete));
        return new MatchmakingHttpRoutes(find, new CancelMatchSearchUseCase(queue), configuration.origins(), progress);
    }
}
