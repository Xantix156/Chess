package software.ulpgc.chess.infrastructure.adapters.persistence;

import java.nio.file.Path;

record GameFiles(Path root) {
    GameFiles { root = root.toAbsolutePath().normalize(); }

    boolean valid(String id) {
        return id != null && id.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,127}");
    }

    Path pgn(String id) { return directory(id).resolve(id + ".pgn"); }

    private Path directory(String id) {
        return root.resolve(id.substring(0, Math.min(2, id.length())));
    }
}
