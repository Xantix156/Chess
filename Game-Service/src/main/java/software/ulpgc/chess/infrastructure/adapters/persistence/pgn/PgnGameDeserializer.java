package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.domain.MoveRules;
import software.ulpgc.chess.architecture.application.model.*;
import software.ulpgc.chess.architecture.application.ports.GameDeserializer;
import software.ulpgc.chess.architecture.application.ports.PositionDeserializer;
import java.time.Instant;
import java.util.List;

public final class PgnGameDeserializer implements GameDeserializer {
    private final PositionDeserializer positions;
    private final PgnHistoryReader history;
    private final PgnResult results;
    private final MoveRules rules;

    public PgnGameDeserializer(PositionDeserializer positions, MoveRules rules) {
        this.positions = positions;
        this.history = new PgnHistoryReader(rules);
        this.results = new PgnResult(rules);
        this.rules = rules;
    }

    @Override
    public Game deserialize(String data) {
        PgnDocument document = PgnDocument.read(data);
        requireMetadata(document);
        String id = document.required("GameId");
        Instant createdAt = Instant.parse(document.required("CreatedAt"));
        Position initial = initial(document);
        List<GameEvent> moves = history.read(document, initial, createdAt);
        Game game = new PgnAgreement().read(new Game(id, initial, moves, createdAt), document, rules);
        results.require(game, document.required("Result"), document.moves().getLast());
        if (!document.required("PlyCount").equals(String.valueOf(moves.size()))) throw new IllegalArgumentException("Incorrect ply count");
        return game;
    }

    private void requireMetadata(PgnDocument document) {
        for (String tag : List.of("Event", "Site", "Date", "Round", "White", "Black", "Result")) document.required(tag);
        if (!document.required("StorageVersion").equals("1")) {
            throw new IllegalArgumentException("Unsupported PGN storage version");
        }
    }

    private Position initial(PgnDocument document) {
        String setup = document.tags().getOrDefault("SetUp", "0");
        if (setup.equals("1")) return positions.deserialize(document.required("FEN"));
        if (!setup.equals("0") || document.tags().containsKey("FEN")) throw new IllegalArgumentException("Invalid PGN setup");
        return positions.deserialize(PgnTags.INITIAL_FEN);
    }
}
