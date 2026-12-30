package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

record PgnDocument(Map<String, String> tags, List<String> moves) {
    static PgnDocument read(String data) {
        Iterator<String> tokens = PgnTokens.read(data).iterator();
        if (!tokens.hasNext()) throw new IllegalArgumentException("Missing PGN game");
        PgnDocument document = next(tokens);
        if (tokens.hasNext()) throw new IllegalArgumentException("Expected a single PGN game");
        return document;
    }

    private static PgnDocument next(Iterator<String> tokens) {
        Map<String, String> tags = new LinkedHashMap<>();
        List<String> moves = new ArrayList<>();
        while (tokens.hasNext()) {
            String token = tokens.next();
            if (token.startsWith("[") && moves.isEmpty()) addTag(tags, token);
            else {
                moves.add(token);
                if (PgnResult.isResult(token)) return new PgnDocument(Map.copyOf(tags), List.copyOf(moves));
            }
        }
        throw new IllegalArgumentException("Missing PGN termination marker");
    }

    private static void addTag(Map<String, String> tags, String token) {
        var tag = PgnTags.read(token);
        if (tags.putIfAbsent(tag.getKey(), tag.getValue()) != null) throw new IllegalArgumentException("Duplicate PGN tag");
    }

    String required(String key) {
        String value = tags.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing PGN tag: " + key);
        return value;
    }
}
