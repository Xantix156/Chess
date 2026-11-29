package software.ulpgc.chess.infrastructure.adapters;

import software.ulpgc.chess.architecture.application.ports.GameIdGenerator;

import java.util.UUID;

public class UuidGameIdGenerator implements GameIdGenerator {
    @Override
    public String next() {
        return UUID.randomUUID().toString();
    }
}
