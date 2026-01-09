package com.example.chess.model;

public class Board {
    private final Piece[][] board = new Piece[8][8];

    public Piece getPiece(Position p) {
        if (!p.inBounds()) return null;
        return board[p.getY()][p.getX()];
    }

    public void setPiece(Position p, Piece piece) {
        if (!p.inBounds()) return;
        board[p.getY()][p.getX()] = piece;
    }

    public String[][] asStrings() {
        String[][] out = new String[8][8];
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                Piece p = board[y][x];
                out[y][x] = p == null ? null : p.toString();
            }
        }
        return out;
    }

    public Board copy() {
        Board b = new Board();
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                b.board[y][x] = this.board[y][x];
            }
        }
        return b;
    }
}
