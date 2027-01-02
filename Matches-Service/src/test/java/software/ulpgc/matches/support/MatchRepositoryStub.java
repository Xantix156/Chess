package software.ulpgc.matches.support;

import software.ulpgc.matches.architecture.application.domain.DuplicateMatchGameException;
import software.ulpgc.matches.architecture.application.model.Match;
import software.ulpgc.matches.architecture.application.ports.MatchRepository;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class MatchRepositoryStub implements MatchRepository {
    private final Map<String, Match> matches = new HashMap<>();

    @Override
    public void save(Match match) {
        if (matches.containsKey(match.id())) throw new IllegalStateException("Duplicate match identifier");
        if (matches.values().stream().anyMatch(current -> current.gameId().equals(match.gameId()))) {
            throw new DuplicateMatchGameException();
        }
        matches.put(match.id(), match);
    }

    @Override
    public Optional<Match> findById(String id) {
        return Optional.ofNullable(matches.get(id));
    }
}
