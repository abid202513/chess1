package com.example.chess.model;

public class Board {

    private final Piece[][] board = new Piece[8][8];

    // ================= CASTLING RIGHTS =================
    public boolean whiteKingMoved = false;
    public boolean whiteRookAMoved = false;
    public boolean whiteRookHMoved = false;

    public boolean blackKingMoved = false;
    public boolean blackRookAMoved = false;
    public boolean blackRookHMoved = false;

    // ================= BASIC BOARD =================

    public Piece getPiece(Position p) {
        if (!p.inBounds()) return null;
        return board[p.getY()][p.getX()];
    }

    public void setPiece(Position p, Piece piece) {
        if (!p.inBounds()) return;
        board[p.getY()][p.getX()] = piece;
    }

    // ================= APPLY MOVE =================

    public void applyMove(Move move) {
        Piece piece = getPiece(move.getFrom());
        if (piece == null) return;

        // ---- Update castling rights ----
        if (piece.getType() == PieceType.KING) {
            if (piece.getColor() == Color.WHITE) whiteKingMoved = true;
            else blackKingMoved = true;
        }

        if (piece.getType() == PieceType.ROOK) {
            if (piece.getColor() == Color.WHITE) {
                if (move.getFrom().getX() == 0) whiteRookAMoved = true;
                if (move.getFrom().getX() == 7) whiteRookHMoved = true;
            } else {
                if (move.getFrom().getX() == 0) blackRookAMoved = true;
                if (move.getFrom().getX() == 7) blackRookHMoved = true;
            }
        }

        // ---- En Passant Capture ----
        if (move.isEnPassant()) {
            int dir = piece.getColor() == Color.WHITE ? 1 : -1;
            Position capturedPawn = new Position(
                    move.getTo().getX(),
                    move.getTo().getY() + dir
            );
            setPiece(capturedPawn, null);
        }

        // ---- Castling rook move ----
        if (piece.getType() == PieceType.KING &&
            Math.abs(move.getFrom().getX() - move.getTo().getX()) == 2) {

            int y = move.getFrom().getY();

            // Kingside
            if (move.getTo().getX() == 6) {
                Piece rook = getPiece(new Position(7, y));
                setPiece(new Position(5, y), rook);
                setPiece(new Position(7, y), null);
            }
            // Queenside
            else {
                Piece rook = getPiece(new Position(0, y));
                setPiece(new Position(3, y), rook);
                setPiece(new Position(0, y), null);
            }
        }

        // ---- Normal move ----
        setPiece(move.getTo(), piece);
        setPiece(move.getFrom(), null);

        // ---- Promotion ----
        if (move.getPromotion() != null) {
            setPiece(
                    move.getTo(),
                    new Piece(move.getPromotion(), piece.getColor())
            );
        }
    }

    // ================= UTILITIES =================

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

        // copy castling rights
        b.whiteKingMoved = this.whiteKingMoved;
        b.whiteRookAMoved = this.whiteRookAMoved;
        b.whiteRookHMoved = this.whiteRookHMoved;
        b.blackKingMoved = this.blackKingMoved;
        b.blackRookAMoved = this.blackRookAMoved;
        b.blackRookHMoved = this.blackRookHMoved;

        return b;
    }
}
