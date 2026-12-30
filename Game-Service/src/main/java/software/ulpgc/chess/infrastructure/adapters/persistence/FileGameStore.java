package software.ulpgc.chess.infrastructure.adapters.persistence;

import software.ulpgc.chess.architecture.application.ports.GameStore;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.WRITE;

public class FileGameStore implements GameStore {
    private static final ConcurrentHashMap<Path, Object> JVM_LOCKS = new ConcurrentHashMap<>();
    private final Path root;
    private final Object jvmLock;
    private final AtomicGameFile snapshots = new AtomicGameFile();

    public FileGameStore(Path root) {
        this.root = root.toAbsolutePath().normalize();
        this.jvmLock = JVM_LOCKS.computeIfAbsent(this.root, ignored -> new Object());
    }

    @Override
    public Optional<String> load(String id) {
        if (!valid(id)) return Optional.empty();
        try {
            return read(file(id));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    public void save(String id, String game) {
        locked(id, path -> {
            snapshots.write(path, game);
            return Optional.of(game);
        });
    }

    @Override
    public Optional<String> update(String id, UnaryOperator<String> change) {
        if (!valid(id)) return Optional.empty();
        return locked(id, path -> {
            Optional<String> previous = read(path);
            if (previous.isEmpty()) return Optional.empty();
            String next = change.apply(previous.get());
            snapshots.write(path, next);
            return Optional.of(next);
        });
    }

    private Optional<String> locked(String id, FileOperation operation) {
        if (!valid(id)) throw new IllegalArgumentException("Invalid game identifier");
        synchronized (jvmLock) {
            try {
                return withFileLock(file(id), id, operation);
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }
    }

    private Optional<String> withFileLock(Path path, String id, FileOperation operation) throws IOException {
        Files.createDirectories(path.getParent());
        Path lockPath = path.resolveSibling(id + ".lock");
        try (FileChannel channel = FileChannel.open(lockPath, CREATE, WRITE);
             var ignored = channel.lock()) {
            return operation.execute(path);
        }
    }

    private Optional<String> read(Path path) throws IOException {
        if (!Files.exists(path)) return Optional.empty();
        return Optional.of(Files.readString(path, StandardCharsets.UTF_8));
    }

    private Path file(String id) {
        return root.resolve(id.substring(0, Math.min(2, id.length()))).resolve(id + ".json");
    }

    private boolean valid(String id) {
        return id != null && id.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,127}");
    }

    @FunctionalInterface
    private interface FileOperation {
        Optional<String> execute(Path path) throws IOException;
    }
}
