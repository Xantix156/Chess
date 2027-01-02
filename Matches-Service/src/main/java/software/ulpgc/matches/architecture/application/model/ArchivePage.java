package software.ulpgc.matches.architecture.application.model;

import java.util.List;

public record ArchivePage(List<ArchivedMatch> matches, long total, int page, boolean incomplete) {
    public static final int SIZE = 10;
    public ArchivePage { matches = List.copyOf(matches); }
    public ArchivePage withIncomplete(boolean value) { return new ArchivePage(matches, total, page, value); }
}
