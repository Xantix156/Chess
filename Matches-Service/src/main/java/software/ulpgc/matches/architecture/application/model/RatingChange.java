package software.ulpgc.matches.architecture.application.model;

public record RatingChange(String matchId, String winnerId, String loserId, int points) {}
