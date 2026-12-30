package software.ulpgc.chess.infrastructure.adapters;

import software.ulpgc.chess.architecture.application.model.File;
import software.ulpgc.chess.architecture.application.model.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class FenPositionSerializer {
    public String serialize(Position position) {
        return board(position.board()) + " " + state(position.state());
    }

    private String board(Board board) {
        return IntStream.range(0, 8).mapToObj(index -> rank(board, Rank.values()[7 - index]))
                .collect(Collectors.joining("/"));
    }

    private String rank(Board board, Rank rank) {
        StringBuilder fen = new StringBuilder();
        int empty = 0;
        for (File file : File.values()) {
            Piece piece = board.pieceAt(new Square(file, rank));
            if (piece == null) empty++;
            else {
                appendEmpty(fen, empty);
                empty = 0;
                fen.append(symbol(piece));
            }
        }
        appendEmpty(fen, empty);
        return fen.toString();
    }

    private void appendEmpty(StringBuilder fen, int empty) {
        if (empty > 0) fen.append(empty);
    }

    private String state(State state) {
        return String.join(" ", state.turn() == Color.White ? "w" : "b", castling(state),
                enPassant(state.enPassantSquare()), String.valueOf(state.halfmoveClock()), String.valueOf(state.fullmoveNumber()));
    }

    private String castling(State state) {
        String castling = (state.whiteKingSideCastling() ? "K" : "")
                + (state.whiteQueenSideCastling() ? "Q" : "")
                + (state.blackKingSideCastling() ? "k" : "")
                + (state.blackQueenSideCastling() ? "q" : "");
        return castling.isEmpty() ? "-" : castling;
    }

    private String enPassant(Square square) {
        return square == null ? "-" : "" + square.file().getSymbol() + square.rank().getValue();
    }

    private char symbol(Piece piece) {
        return switch (piece) {
            case WhitePawn -> 'P'; case BlackPawn -> 'p';
            case WhiteRook -> 'R'; case BlackRook -> 'r';
            case WhiteKnight -> 'N'; case BlackKnight -> 'n';
            case WhiteBishop -> 'B'; case BlackBishop -> 'b';
            case WhiteQueen -> 'Q'; case BlackQueen -> 'q';
            case WhiteKing -> 'K'; case BlackKing -> 'k';
        };
    }
}
