package software.ulpgc.chess.architecture.application.domain;

import software.ulpgc.chess.architecture.application.domain.rules.PieceMovementRule;
import software.ulpgc.chess.architecture.application.domain.rules.piecemoves.*;
import software.ulpgc.chess.architecture.application.model.Piece;

final class PieceMovements {
    private static final PieceMovementRule PAWN = new PawnMovementRule();
    private static final PieceMovementRule ROOK = new RookMovementRule();
    private static final PieceMovementRule KNIGHT = new KnightMovementRule();
    private static final PieceMovementRule BISHOP = new BishopMovementRule();
    private static final PieceMovementRule QUEEN = new QueenMovementRule();
    private static final PieceMovementRule KING = new KingMovementRule();

    PieceMovementRule forPiece(Piece piece) {
        return switch (piece) {
            case WhitePawn, BlackPawn -> PAWN;
            case WhiteRook, BlackRook -> ROOK;
            case WhiteKnight, BlackKnight -> KNIGHT;
            case WhiteBishop, BlackBishop -> BISHOP;
            case WhiteQueen, BlackQueen -> QUEEN;
            case WhiteKing, BlackKing -> KING;
        };
    }
}
