package software.ulpgc.matches.infrastructure.adapters;

import software.ulpgc.matches.architecture.application.ports.MatchIdGenerator;
import java.util.UUID;

public final class UuidMatchIdGenerator implements MatchIdGenerator {
    @Override
    public String next() {
        return UUID.randomUUID().toString();
    }
}
