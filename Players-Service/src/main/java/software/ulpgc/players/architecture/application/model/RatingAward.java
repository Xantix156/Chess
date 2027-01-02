package software.ulpgc.players.architecture.application.model;

public record RatingAward(String matchId, String winnerId, String loserId, int points) {}
