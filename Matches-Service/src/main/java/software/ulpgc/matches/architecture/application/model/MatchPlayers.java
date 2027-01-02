package software.ulpgc.matches.architecture.application.model;

public record MatchPlayers(String whitePlayerId, String blackPlayerId) {
    public MatchPlayers {
        requirePlayer(whitePlayerId);
        requirePlayer(blackPlayerId);
        if (whitePlayerId.equals(blackPlayerId)) throw new IllegalArgumentException("A match requires two different players");
    }

    private static void requirePlayer(String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("A participant needs a player identifier");
    }
}
