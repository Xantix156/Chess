package software.ulpgc.chess.infrastructure.adapters.persistence.pgn;

final class PgnLines {
    private final StringBuilder text = new StringBuilder();
    private int column = 0;

    void add(String token) {
        if (column > 0) {
            boolean wrap = column + token.length() + 1 >= 80;
            text.append(wrap ? '\n' : ' ');
            column = wrap ? 0 : column + 1;
        }
        text.append(token);
        column += token.length();
    }

    String finish() {
        return text + "\n\n";
    }
}
