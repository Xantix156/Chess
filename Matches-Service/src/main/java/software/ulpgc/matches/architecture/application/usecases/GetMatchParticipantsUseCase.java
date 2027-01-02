package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.*;

public final class GetMatchParticipantsUseCase {
    private final GetMatchUseCase get;
    private final PlayerProfiles profiles;

    public GetMatchParticipantsUseCase(MatchRepository matches, PlayerProfiles profiles) {
        get = new GetMatchUseCase(matches); this.profiles = profiles;
    }

    public ParticipantsResult execute(String id) {
        var result = get.execute(id);
        if (!result.succeeded()) return new ParticipantsResult(null, result.error());
        var players = result.match().players();
        return new ParticipantsResult(new MatchParticipants(profiles.get(players.whitePlayerId()), profiles.get(players.blackPlayerId())), null);
    }
}
