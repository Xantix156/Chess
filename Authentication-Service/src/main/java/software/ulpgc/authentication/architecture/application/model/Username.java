package software.ulpgc.authentication.architecture.application.model;

public record Username(String value) {
    public Username {
        if (value == null || value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("A username needs readable characters");
        }
        value = value.strip();
        if (value.isBlank() || value.codePointCount(0, value.length()) > 50) {
            throw new IllegalArgumentException("Usernames need 1 to 50 characters");
        }
    }
}
