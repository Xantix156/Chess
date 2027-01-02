package software.ulpgc.players.architecture.application.model;

public record AccountCreationResult(Identity identity, AccountCreationError error) {
    public static AccountCreationResult success(Identity identity) {
        return new AccountCreationResult(identity, null);
    }

    public static AccountCreationResult failure(AccountCreationError error) {
        return new AccountCreationResult(null, error);
    }

    public boolean succeeded() {
        return error == null;
    }
}
