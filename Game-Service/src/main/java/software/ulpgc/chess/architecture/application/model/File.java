package software.ulpgc.chess.architecture.application.model;

public enum File {
    A('a'), B('b'), C('c'), D('d'), E('e'),
    F('f'), G('g'), H('h');

    private char symbol;

    File(char symbol) {
        this.symbol = symbol;
    }

    public char getSymbol() {
        return symbol;
    }
}
