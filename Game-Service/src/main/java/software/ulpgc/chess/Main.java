package software.ulpgc.chess;

import software.ulpgc.chess.architecture.application.model.Square;

import static software.ulpgc.chess.architecture.application.model.File.A;
import static software.ulpgc.chess.architecture.application.model.Rank.R1;

public class Main {
    public static void main(String[] args) {
        Square a = new Square(A, R1);
        Square b = new Square(A, R1);

        System.out.println(a == b);
        System.out.println(a.equals(b));
    }
}
