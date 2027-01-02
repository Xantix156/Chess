package software.ulpgc.matches.architecture.application.model;

import java.time.Instant;

public record MatchSearch(String requestId, String playerId, Match match, Instant expiresAt) {
    public boolean matched() { return match != null; }
}
