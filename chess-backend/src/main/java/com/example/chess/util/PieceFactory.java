package com.example.chess.util;

import com.example.chess.model.*;

public class PieceFactory {

    public static void setupInitial(Board board) {
        // Pawns
        for (int x = 0; x < 8; x++) {
            board.setPiece(new Position(x, 1), new Piece(PieceType.PAWN, Color.BLACK));
            board.setPiece(new Position(x, 6), new Piece(PieceType.PAWN, Color.WHITE));
        }

        // Rooks
        board.setPiece(new Position(0, 0), new Piece(PieceType.ROOK, Color.BLACK));
        board.setPiece(new Position(7, 0), new Piece(PieceType.ROOK, Color.BLACK));
        board.setPiece(new Position(0, 7), new Piece(PieceType.ROOK, Color.WHITE));
        board.setPiece(new Position(7, 7), new Piece(PieceType.ROOK, Color.WHITE));

        // Knights
        board.setPiece(new Position(1, 0), new Piece(PieceType.KNIGHT, Color.BLACK));
        board.setPiece(new Position(6, 0), new Piece(PieceType.KNIGHT, Color.BLACK));
        board.setPiece(new Position(1, 7), new Piece(PieceType.KNIGHT, Color.WHITE));
        board.setPiece(new Position(6, 7), new Piece(PieceType.KNIGHT, Color.WHITE));

        // Bishops
        board.setPiece(new Position(2, 0), new Piece(PieceType.BISHOP, Color.BLACK));
        board.setPiece(new Position(5, 0), new Piece(PieceType.BISHOP, Color.BLACK));
        board.setPiece(new Position(2, 7), new Piece(PieceType.BISHOP, Color.WHITE));
        board.setPiece(new Position(5, 7), new Piece(PieceType.BISHOP, Color.WHITE));

        // Queens
        board.setPiece(new Position(3, 0), new Piece(PieceType.QUEEN, Color.BLACK));
        board.setPiece(new Position(3, 7), new Piece(PieceType.QUEEN, Color.WHITE));

        // Kings
        board.setPiece(new Position(4, 0), new Piece(PieceType.KING, Color.BLACK));
        board.setPiece(new Position(4, 7), new Piece(PieceType.KING, Color.WHITE));
    }
}
