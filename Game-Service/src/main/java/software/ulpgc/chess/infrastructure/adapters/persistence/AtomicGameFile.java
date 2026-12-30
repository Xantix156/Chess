package software.ulpgc.chess.infrastructure.adapters.persistence;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import static java.nio.file.StandardCopyOption.*;
import static java.nio.file.StandardOpenOption.*;

final class AtomicGameFile {
    void write(Path path, String data) throws IOException {
        Path temporary = Files.createTempFile(path.getParent(), ".game-", ".tmp");
        try {
            writeContents(temporary, data);
            Files.move(temporary, path, ATOMIC_MOVE, REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void writeContents(Path path, String data) throws IOException {
        try (FileChannel channel = FileChannel.open(path, WRITE, TRUNCATE_EXISTING)) {
            ByteBuffer bytes = StandardCharsets.UTF_8.encode(data);
            while (bytes.hasRemaining()) channel.write(bytes);
            channel.force(true);
        }
    }
}
