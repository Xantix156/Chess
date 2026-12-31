package software.ulpgc.authentication.architecture.application.model;

import java.util.Objects;

public record Account(Identity identity, String passwordHash) {
    public Account {
        Objects.requireNonNull(identity);
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("An account needs a stored password hash");
        }
    }

    @Override
    public String toString() {
        return "Account[identity=" + identity + ", passwordHash=<redacted>]";
    }
}
