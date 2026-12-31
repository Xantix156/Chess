package software.ulpgc.authentication.architecture.application.model;

public record AuthenticationResult(Identity identity, AuthenticationError error) {
    public AuthenticationResult {
        if ((identity == null) == (error == null)) {
            throw new IllegalArgumentException("A result needs either an identity or an error");
        }
    }

    public static AuthenticationResult success(Identity identity) {
        return new AuthenticationResult(identity, null);
    }

    public static AuthenticationResult failure(AuthenticationError error) {
        return new AuthenticationResult(null, error);
    }

    public boolean succeeded() {
        return error == null;
    }
}
