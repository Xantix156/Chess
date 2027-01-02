package software.ulpgc.matches.architecture.application.usecases;

import software.ulpgc.matches.architecture.application.model.*;
import software.ulpgc.matches.architecture.application.ports.MatchArchive;
import java.time.*;

public final class SearchMatchArchiveUseCase {
    private final MatchArchive archive;
    private final RefreshMatchArchiveUseCase refresh;

    public SearchMatchArchiveUseCase(MatchArchive archive, RefreshMatchArchiveUseCase refresh) { this.archive = archive; this.refresh = refresh; }

    public ArchiveResult execute(Input input) {
        if (input == null) return ArchiveResult.invalid();
        ArchiveFilter filter;
        try {
            filter = new ArchiveFilter(input.name(), input.date() == null || input.date().isBlank() ? null : LocalDate.parse(input.date()), input.page());
        } catch (IllegalArgumentException | DateTimeException exception) { return ArchiveResult.invalid(); }
        boolean incomplete = refresh.execute(filter.date());
        return ArchiveResult.success(archive.search(filter).withIncomplete(incomplete));
    }

    public record Input(String name, String date, int page) {}
}
