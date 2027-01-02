package software.ulpgc.players.infrastructure.adapters;

import software.ulpgc.players.architecture.application.ports.AccountIdGenerator;
import java.util.UUID;

public final class UuidAccountIdGenerator implements AccountIdGenerator {
    @Override
    public String next() {
        return UUID.randomUUID().toString();
    }
}
