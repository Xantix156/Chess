package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.*;

public final class ArchiveMatchUseCase {
    private final MatchArchive archive;
    private final PlayerProfiles profiles;

    public ArchiveMatchUseCase(MatchArchive archive, PlayerProfiles profiles) { this.archive = archive; this.profiles = profiles; }

    public void execute(Match match, MatchOutcome outcome) {
        if (outcome == MatchOutcome.ONGOING || archive.contains(match.id())) return;
        var players = new MatchParticipants(profiles.get(match.players().whitePlayerId()), profiles.get(match.players().blackPlayerId()));
        archive.save(new ArchivedMatch(match, players, outcome));
    }
}
