package software.ulpgc.chess.architecture.application.model;

import static software.ulpgc.chess.architecture.application.model.Color.Black;
import static software.ulpgc.chess.architecture.application.model.Color.White;

public enum Piece {
    WhitePawn,
    WhiteRook,
    WhiteKnight,
    WhiteBishop,
    WhiteKing,
    WhiteQueen,
    BlackPawn,
    BlackRook,
    BlackKnight,
    BlackBishop,
    BlackKing,
    BlackQueen;

    public Color color(){
        return isWhite() ? White : Black;
    }

    public boolean isPawn(){
        return this == WhitePawn || this == BlackPawn;
    }

    public boolean isRook(){
        return this == WhiteRook || this == BlackRook;
    }

    public boolean isKnight(){
        return this == WhiteKnight || this == BlackKnight;
    }

    public boolean isQueen(){
        return this == WhiteQueen || this == BlackQueen;
    }

    public boolean isKing(){
        return this == WhiteKing || this == BlackKing;
    }

    public boolean isBishop(){
        return this == WhiteBishop || this == BlackBishop;
    }

    private boolean isWhite(){
        return this == WhitePawn ||
                this == WhiteBishop ||
                this == WhiteKing ||
                this == WhiteRook ||
                this == WhiteQueen ||
                this == WhiteKnight;
    }

}
