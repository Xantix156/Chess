package software.ulpgc.players.infrastructure.adapters;

import com.password4j.Argon2Function;
import com.password4j.Password;
import com.password4j.types.Argon2;
import software.ulpgc.players.architecture.application.ports.PasswordHasher;

public final class Argon2PasswordHasher implements PasswordHasher {
    private static final Argon2Function FUNCTION = Argon2Function.getInstance(19456, 2, 1, 32, Argon2.ID, 19);

    @Override
    public String hash(String password) {
        return Password.hash(password).addRandomSalt(16).with(FUNCTION).getResult();
    }
}
