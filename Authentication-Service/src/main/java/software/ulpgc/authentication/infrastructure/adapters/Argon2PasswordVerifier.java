package software.ulpgc.authentication.infrastructure.adapters;

import com.password4j.Argon2Function;
import com.password4j.Password;
import com.password4j.types.Argon2;
import software.ulpgc.authentication.architecture.application.ports.PasswordVerifier;
import java.util.UUID;

public final class Argon2PasswordVerifier implements PasswordVerifier {
    private static final String UNKNOWN_ACCOUNT_HASH = unknownAccountHash();

    @Override
    public boolean matches(String password, String passwordHash) {
        String hash = passwordHash == null ? UNKNOWN_ACCOUNT_HASH : passwordHash;
        requireArgon2id(hash);
        if (password == null || password.isEmpty()) return false;
        var function = Argon2Function.getInstanceFromHash(hash);
        boolean verified = Password.check(password, hash).with(function);
        return passwordHash != null && verified;
    }

    private static String unknownAccountHash() {
        var function = Argon2Function.getInstance(19456, 2, 1, 32, Argon2.ID, 19);
        return Password.hash(UUID.randomUUID().toString()).addRandomSalt(16).with(function).getResult();
    }

    private void requireArgon2id(String hash) {
        if (!hash.startsWith("$argon2id$")) {
            throw new IllegalArgumentException("Expected a stored Argon2id password hash");
        }
    }
}
