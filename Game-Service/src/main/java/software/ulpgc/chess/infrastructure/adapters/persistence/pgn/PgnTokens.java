package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class PgnTokens {
    private static final Pattern TOKEN = Pattern.compile(
            "\\s+|\\[[A-Za-z0-9_]+\\s+\"(?:\\\\.|[^\"\\\\\\r\\n])*\"\\s*]|\\{[^}]*}|;[^\\r\\n]*"
                    + "|\\d+\\.+|1/2-1/2|1-0|0-1|\\*|\\$\\d+|[A-Za-z0-9_+#=!?-]+");

    static List<String> read(String data) {
        List<String> tokens = new ArrayList<>();
        var matcher = TOKEN.matcher(data);
        int end = 0;
        while (matcher.find()) {
            if (matcher.start() != end) throw new IllegalArgumentException("Unsupported or malformed PGN token");
            end = matcher.end();
            String token = matcher.group();
            if (!token.isBlank() && !token.startsWith(";")) tokens.add(token);
        }
        if (end != data.length()) throw new IllegalArgumentException("Incomplete PGN token");
        return List.copyOf(tokens);
    }
}
