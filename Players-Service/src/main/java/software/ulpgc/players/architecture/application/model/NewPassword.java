package software.ulpgc.players.architecture.application.model;

public record NewPassword(String value) {
    public NewPassword {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("A password is required");
        int length = value.codePointCount(0, value.length());
        if (length < 12 || length > 128) throw new IllegalArgumentException("Passwords need 12 to 128 characters");
    }

    @Override
    public String toString() {
        return "NewPassword[<redacted>]";
    }
}
