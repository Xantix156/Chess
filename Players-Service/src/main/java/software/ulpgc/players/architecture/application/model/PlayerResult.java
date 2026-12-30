package software.ulpgc.players.architecture.application.model;

public record PlayerResult(Player player, PlayerError error) {
    public static PlayerResult success(Player player) {
        return new PlayerResult(player, null);
    }

    public static PlayerResult failure(PlayerError error) {
        return new PlayerResult(null, error);
    }

    public boolean succeeded() {
        return error == null;
    }
}
