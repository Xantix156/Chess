package software.ulpgc.players.infrastructure.adapters;

import software.ulpgc.players.architecture.application.ports.PlayerIdGenerator;
import java.util.UUID;

public class UuidPlayerIdGenerator implements PlayerIdGenerator {
    @Override
    public String next() {
        return UUID.randomUUID().toString();
    }
}
