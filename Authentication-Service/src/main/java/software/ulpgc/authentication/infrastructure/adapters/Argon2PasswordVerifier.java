package software.ulpgc.authentication.infrastructure.adapters;

import com.password4j.Argon2Function;
import com.password4j.Password;
import software.ulpgc.authentication.architecture.application.ports.PasswordVerifier;

public final class Argon2PasswordVerifier implements PasswordVerifier {
    @Override
    public boolean matches(String password, String passwordHash) {
        requireArgon2id(passwordHash);
        if (password == null || password.isEmpty()) return false;
        var function = Argon2Function.getInstanceFromHash(passwordHash);
        return Password.check(password, passwordHash).with(function);
    }

    private void requireArgon2id(String hash) {
        if (hash == null || !hash.startsWith("$argon2id$")) {
            throw new IllegalArgumentException("Expected a stored Argon2id password hash");
        }
    }
}
