package software.ulpgc.matches.architecture.application.model;

public record MatchResult(Match match, MatchError error) {
    public static MatchResult success(Match match) {
        return new MatchResult(match, null);
    }

    public static MatchResult failure(MatchError error) {
        return new MatchResult(null, error);
    }

    public boolean succeeded() {
        return error == null;
    }
}
