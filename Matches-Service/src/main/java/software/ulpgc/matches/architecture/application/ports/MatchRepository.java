package software.ulpgc.matches.architecture.application.ports;

import software.ulpgc.matches.architecture.application.domain.DuplicateMatchGameException;
import software.ulpgc.matches.architecture.application.model.Match;
import java.util.Optional;

public interface MatchRepository {
    void save(Match match) throws DuplicateMatchGameException;
    Optional<Match> findById(String id);
}
