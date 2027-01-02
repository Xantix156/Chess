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
        var archive = SqliteMatchArchive.open(configuration.database());
        var record = new ArchiveMatchUseCase(archive, new HttpPlayerProfiles(client, configuration.players()));
        var routes = routes(matches, client, configuration, record);
        var refresh = new RefreshMatchArchiveUseCase(archive, new HttpGameOutcomeReader(client, configuration.games()), record);
        var server = new MatchHttpServer(new CreateMatchUseCase(matches, new UuidMatchIdGenerator()), new GetMatchUseCase(matches), routes,
                new MatchArchiveHttpRoutes(new SearchMatchArchiveUseCase(archive, refresh)));
        server.start(configuration.host(), configuration.port());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> { server.close(); client.close(); }));
    }

    private static MatchmakingHttpRoutes routes(SqliteMatchRepository matches, ServiceHttpClient client, MatchesConfiguration configuration, ArchiveMatchUseCase record) {
        var queue = SqliteMatchmakingQueue.open(configuration.database());
        var find = new FindMatchUseCase(queue, new HttpPlayerDirectory(client, configuration.players()),
                new HttpGameCreator(client, configuration.games()), new UuidMatchIdGenerator(), Clock.systemUTC());
        var complete = new CompleteMatchUseCase(matches, new HttpGameOutcomeReader(client, configuration.games()), new HttpRatingGateway(client, configuration.players()), record);
        var progress = new MatchProgressHttpRoutes(new GetMatchParticipantsUseCase(matches, new HttpPlayerProfiles(client, configuration.players())), complete,
                new ApplyMatchActionUseCase(matches, new HttpGameActionGateway(client, configuration.games()), complete));
        return new MatchmakingHttpRoutes(find, new CancelMatchSearchUseCase(queue), configuration.origins(), progress);
    }
}
