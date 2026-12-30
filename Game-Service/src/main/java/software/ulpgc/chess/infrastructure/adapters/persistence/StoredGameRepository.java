package software.ulpgc.chess.infrastructure.adapters.persistence;

import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.architecture.application.ports.GameDeserializer;
import software.ulpgc.chess.architecture.application.ports.GameRepository;
import software.ulpgc.chess.architecture.application.ports.GameSerializer;
import software.ulpgc.chess.architecture.application.ports.GameStore;

import java.util.Optional;
import java.util.function.UnaryOperator;

public class StoredGameRepository implements GameRepository {
    private final GameStore store;
    private final GameSerializer serializer;
    private final GameDeserializer deserializer;

    public StoredGameRepository(GameStore store, GameSerializer serializer, GameDeserializer deserializer) {
        this.store = store;
        this.serializer = serializer;
        this.deserializer = deserializer;
    }

    @Override
    public void save(Game game) {
        store.save(game.id(), serializer.serialize(game));
    }

    @Override
    public Optional<Game> findById(String id) {
        return store.load(id).map(data -> read(id, data));
    }

    @Override
    public Optional<Game> update(String id, UnaryOperator<Game> change) {
        return store.update(id, data -> {
            Game next = change.apply(read(id, data));
            if (!id.equals(next.id())) throw new IllegalArgumentException("An update cannot change the game identifier");
            return serializer.serialize(next);
        }).map(data -> read(id, data));
    }

    private Game read(String id, String data) {
        Game game = deserializer.deserialize(data);
        if (!id.equals(game.id())) throw new IllegalArgumentException("Stored game identifier mismatch");
        return game;
    }
}
