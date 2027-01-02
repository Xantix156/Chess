package software.ulpgc.matches.architecture.application.model;

public record MatchmakingResult(MatchSearch search, MatchmakingError error) {
    public static MatchmakingResult success(MatchSearch search) { return new MatchmakingResult(search, null); }
    public static MatchmakingResult failure(MatchmakingError error) { return new MatchmakingResult(null, error); }
    public boolean succeeded() { return error == null; }
}
