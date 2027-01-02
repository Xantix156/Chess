package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import software.ulpgc.chess.architecture.application.model.Game;
import software.ulpgc.chess.infrastructure.adapters.FenPositionSerializer;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class PgnTags {
    static final String INITIAL_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private static final Pattern TAG = Pattern.compile("\\[([A-Za-z0-9_]+)\\s+\"((?:\\\\[\\\\\"]|[^\"\\\\\\r\\n])*)\"\\s*]");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd").withZone(ZoneOffset.UTC);
    private final FenPositionSerializer positions = new FenPositionSerializer();

    String write(Game game, String result) {
        Map<String, String> tags = roster(game, result);
        tags.putAll(extra(game));
        return tags.entrySet().stream().map(entry -> tag(entry.getKey(), entry.getValue()))
                .collect(Collectors.joining("\n")) + "\n\n";
    }

    private Map<String, String> roster(Game game, String result) {
        Map<String, String> tags = new LinkedHashMap<>();
        tags.put("Event", "Casual Game");
        tags.put("Site", "?");
        tags.put("Date", DATE.format(game.createdAt()));
        tags.put("Round", "-");
        tags.put("White", "?");
        tags.put("Black", "?");
        tags.put("Result", result);
        return tags;
    }

    private Map<String, String> extra(Game game) {
        Map<String, String> tags = new TreeMap<>();
        tags.put("CreatedAt", game.createdAt().toString());
        tags.put("GameId", game.id());
        tags.put("PlyCount", String.valueOf(game.history().size()));
        tags.put("StorageVersion", "1");
        tags.putAll(new PgnAgreement().tags(game));
        String fen = positions.serialize(game.initialPosition());
        if (!fen.equals(INITIAL_FEN)) { tags.put("SetUp", "1"); tags.put("FEN", fen); }
        return tags;
    }

    private String tag(String name, String value) {
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) throw new IllegalArgumentException("Invalid PGN tag value");
        return "[" + name + " \"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"]";
    }

    static Map.Entry<String, String> read(String token) {
        var matcher = TAG.matcher(token);
        if (!matcher.matches()) throw new IllegalArgumentException("Invalid PGN tag");
        return Map.entry(matcher.group(1), unescape(matcher.group(2)));
    }

    private static String unescape(String value) {
        StringBuilder text = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            text.append(current == '\\' ? value.charAt(++index) : current);
        }
        return text.toString();
    }
}
