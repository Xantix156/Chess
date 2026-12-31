package software.ulpgc.authentication.architecture.application.model;

import java.util.Objects;

public record Identity(String id, Username username) {
    public Identity {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("An identity needs an identifier");
        Objects.requireNonNull(username);
    }
}
