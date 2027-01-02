package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.domain.RemoteServiceException;
import software.ulpgc.matches.architecture.application.ports.*;
import java.time.LocalDate;

public final class RefreshMatchArchiveUseCase {
    private final MatchArchive archive;
    private final GameOutcomeReader games;
    private final ArchiveMatchUseCase record;

    public RefreshMatchArchiveUseCase(MatchArchive archive, GameOutcomeReader games, ArchiveMatchUseCase record) {
        this.archive = archive; this.games = games; this.record = record;
    }

    public boolean execute(LocalDate date) {
        boolean incomplete = false;
        for (var match : archive.pending(date)) {
            try { record.execute(match, games.read(match.gameId())); }
            catch (RemoteServiceException exception) { incomplete = true; }
        }
        return incomplete;
    }
}
