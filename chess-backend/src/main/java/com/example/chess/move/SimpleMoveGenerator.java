package com.example.chess.move;

import com.example.chess.model.*;

// Minimal move generator: checks bounds, presence, and prevents capturing own pieces.
public class SimpleMoveGenerator implements MoveGenerator {

    @Override
    public boolean isLegal(Board board, Move move, Color turn) {
        Position from = move.getFrom();
        Position to = move.getTo();
        if (!from.inBounds() || !to.inBounds()) return false;
        Piece p = board.getPiece(from);
        if (p == null) return false;
        if (p.getColor() != turn) return false;
        Piece dest = board.getPiece(to);
        if (dest != null && dest.getColor() == p.getColor()) return false;

        // Very simple rule set: allow any piece to move like a king (one square) or capture.
        int dx = Math.abs(to.getX() - from.getX());
        int dy = Math.abs(to.getY() - from.getY());
        if (dx <= 1 && dy <= 1) return true;

        // Pawns: allow forward one (no en-passant/promotion)
        if (p.getType() == PieceType.PAWN) {
            int dir = p.getColor() == Color.WHITE ? -1 : 1; // white moves up (y decreasing)
            if (to.getX() == from.getX() && to.getY() - from.getY() == dir && dest == null) return true;
            if (dx == 1 && to.getY() - from.getY() == dir && dest != null) return true; // capture
        }

        // More complete movement rules to be implemented later.
        return false;
    }
}
