package software.ulpgc.players.architecture.application.model;

public record PlayerName(String value) {
    public PlayerName {
        if (value == null || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("A player needs a readable name");
        }
        value = value.strip();
        int length = value.codePointCount(0, value.length());
        if (value.isBlank() || length > 50) throw new IllegalArgumentException("Names need 1 to 50 characters");
    }
}
