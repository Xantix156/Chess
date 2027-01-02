package software.ulpgc.matches.architecture.application.model;

import java.util.Objects;

public record ArchivedMatch(Match match, MatchParticipants participants, MatchOutcome outcome) {
    public ArchivedMatch {
        Objects.requireNonNull(match); Objects.requireNonNull(participants); Objects.requireNonNull(outcome);
        if (outcome == MatchOutcome.ONGOING) throw new IllegalArgumentException("Only finished matches can be archived");
    }
}
