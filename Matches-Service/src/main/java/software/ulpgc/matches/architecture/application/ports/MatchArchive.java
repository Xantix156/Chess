package software.ulpgc.matches.architecture.application.ports;

import software.ulpgc.matches.architecture.application.model.*;
import java.time.LocalDate;
import java.util.List;

public interface MatchArchive {
    boolean contains(String matchId);
    void save(ArchivedMatch match);
    List<Match> pending(LocalDate date);
    ArchivePage search(ArchiveFilter filter);
}
