package software.ulpgc.players.architecture.application.usecases;

import org.junit.jupiter.api.Test;
import software.ulpgc.players.architecture.application.model.*;
import software.ulpgc.players.architecture.application.ports.PlayerRepository;
import software.ulpgc.players.support.PlayerRepositoryStub;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import static org.junit.jupiter.api.Assertions.*;

class PlayerUseCasesTest {
    private final PlayerRepository repository = new PlayerRepositoryStub();
    private final CreatePlayerUseCase create = new CreatePlayerUseCase(repository, () -> "player-1");

    @Test
    void createsLoadsAndRenamesUsingInjectedPorts() {
        Player original = create.execute(" Ana ").player();
        assertEquals("player-1", original.id());
        assertEquals("Ana", original.name().value());
        assertNotNull(original.createdAt());
        assertEquals(original, new GetPlayerUseCase(repository).execute(original.id()).player());
        var result = new UpdatePlayerUseCase(repository).execute(new UpdatePlayerUseCase.Input(original.id(), " María "));
        assertTrue(result.succeeded());
        assertEquals(original.withName(new PlayerName("María")), result.player());
        assertEquals(result.player(), new GetPlayerUseCase(repository).execute(original.id()).player());
    }

    @Test
    void displayNamesDoNotIdentifyAccountsAndCanBeShared() {
        AtomicInteger sequence = new AtomicInteger();
        var useCase = new CreatePlayerUseCase(repository, () -> "player-" + sequence.incrementAndGet());
        Player first = useCase.execute("Ana").player();
        Player second = useCase.execute("Ana").player();
        assertNotEquals(first.id(), second.id());
        assertEquals(first.name(), second.name());
        assertEquals(first, repository.findById(first.id()).orElseThrow());
    }

    @Test
    void invalidNamesDoNotAllocateIdentifiersOrModifyExistingProfiles() {
        Player original = create.execute("Ana").player();
        var invalidCreate = new CreatePlayerUseCase(repository, () -> { fail("Must validate before allocating an ID"); return "unused"; });
        for (String value : new String[]{null, "", "  ", "x".repeat(51), "Ana\n"}) {
            assertEquals(PlayerError.INVALID_NAME, invalidCreate.execute(value).error());
            assertEquals(PlayerError.INVALID_NAME,
                    new UpdatePlayerUseCase(repository).execute(new UpdatePlayerUseCase.Input(original.id(), value)).error());
        }
        assertEquals(original, repository.findById(original.id()).orElseThrow());
    }

    @Test
    void missingPlayersCannotBeLoadedOrCreatedThroughAnUpdate() {
        var get = new GetPlayerUseCase(repository);
        var update = new UpdatePlayerUseCase(repository);
        for (String id : new String[]{null, "", " ", "missing"}) {
            assertEquals(PlayerError.PLAYER_NOT_FOUND, get.execute(id).error());
            assertEquals(PlayerError.PLAYER_NOT_FOUND, update.execute(new UpdatePlayerUseCase.Input(id, "Ana")).error());
        }
        assertEquals(PlayerError.PLAYER_NOT_FOUND, update.execute(null).error());
        assertTrue(repository.findById("missing").isEmpty());
    }

    @Test
    void storageAndIdentifierFailuresBecomeApplicationErrors() {
        PlayerRepository broken = new BrokenRepository();
        assertEquals(PlayerError.INTERNAL_ERROR, new CreatePlayerUseCase(broken, () -> "player-1").execute("Ana").error());
        assertEquals(PlayerError.INTERNAL_ERROR, new GetPlayerUseCase(broken).execute("player-1").error());
        assertEquals(PlayerError.INTERNAL_ERROR,
                new UpdatePlayerUseCase(broken).execute(new UpdatePlayerUseCase.Input("player-1", "Ana")).error());
        var brokenIds = new CreatePlayerUseCase(repository, () -> { throw new IllegalStateException(); });
        assertEquals(PlayerError.INTERNAL_ERROR, brokenIds.execute("Ana").error());
    }

    private static final class BrokenRepository implements PlayerRepository {
        @Override public void save(Player player) { throw new IllegalStateException(); }
        @Override public Optional<Player> findById(String id) { throw new IllegalStateException(); }
        @Override public Optional<Player> update(String id, UnaryOperator<Player> change) { throw new IllegalStateException(); }
    }
}
