package software.ulpgc.chess.infrastructure.adapters.persistence;

import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.ports.GameRepository;
import software.ulpgc.chess.architecture.application.ports.PositionDeserializer;
import software.ulpgc.chess.infrastructure.adapters.persistence.pgn.PgnGameDeserializer;
import software.ulpgc.chess.infrastructure.adapters.persistence.pgn.PgnGameSerializer;
import java.nio.file.Path;

public final class GamePersistence {
    private GamePersistence() {}

    public static GameRepository open(Path directory, PositionDeserializer positions) {
        var rules = new MoveRules();
        var reader = new PgnGameDeserializer(positions, rules);
        return new StoredGameRepository(new FileGameStore(directory), new PgnGameSerializer(rules), reader);
    }
}
