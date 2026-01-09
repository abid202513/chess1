package com.example.chess.move;

import com.example.chess.model.*;

public class FullMoveGenerator implements MoveGenerator {

    @Override
    public boolean isLegal(Board board, Move move, Color turn) {
        return isLegal(board, move, turn, null);
    }

    public boolean isLegal(Board board, Move move, Color turn, Move lastMove) {
        Position from = move.getFrom();
        Position to = move.getTo();
        if (!from.inBounds() || !to.inBounds()) return false;
        Piece p = board.getPiece(from);
        if (p == null) return false;
        if (p.getColor() != turn) return false;
        Piece dest = board.getPiece(to);
        if (dest != null && dest.getColor() == p.getColor()) return false;

        int dx = to.getX() - from.getX();
        int dy = to.getY() - from.getY();
        int adx = Math.abs(dx);
        int ady = Math.abs(dy);

        switch (p.getType()) {
            case KING:
                // normal king move
                if (Math.max(adx, ady) == 1) return !wouldBeInCheck(board, from, to, p.getColor());
                // castling: two-square horizontal move
                if (ady == 0 && adx == 2) {
                    // ensure king is in original position
                    int y = from.getY();
                    // determine rook position
                    if (dx > 0) { // kingside
                        Position rookPos = new Position(7, y);
                        Piece rook = board.getPiece(rookPos);
                        if (rook == null || rook.getType() != PieceType.ROOK || rook.getColor() != p.getColor()) return false;
                        // path clear
                        if (board.getPiece(new Position(5, y)) != null) return false;
                        if (board.getPiece(new Position(6, y)) != null) return false;
                        // cannot be in check or pass through attacked squares
                        if (isSquareAttacked(board, from, opposite(p.getColor()))) return false;
                        if (isSquareAttacked(board, new Position(5, y), opposite(p.getColor()))) return false;
                        return true;
                    } else { // queenside
                        Position rookPos = new Position(0, y);
                        Piece rook = board.getPiece(rookPos);
                        if (rook == null || rook.getType() != PieceType.ROOK || rook.getColor() != p.getColor()) return false;
                        if (board.getPiece(new Position(1, y)) != null) return false;
                        if (board.getPiece(new Position(2, y)) != null) return false;
                        if (board.getPiece(new Position(3, y)) != null) return false;
                        if (isSquareAttacked(board, from, opposite(p.getColor()))) return false;
                        if (isSquareAttacked(board, new Position(3, y), opposite(p.getColor()))) return false;
                        return true;
                    }
                }
                return false;
            case QUEEN:
                return slidingCheck(board, from, to, adx, ady);
            case ROOK:
                if (adx == 0 || ady == 0) return slidingCheck(board, from, to, adx, ady);
                return false;
            case BISHOP:
                if (adx == ady) return slidingCheck(board, from, to, adx, ady);
                return false;
            case KNIGHT:
                return (adx == 1 && ady == 2) || (adx == 2 && ady == 1);
            case PAWN:
                int dir = p.getColor() == Color.WHITE ? -1 : 1;
                // forward one
                if (dx == 0 && dy == dir && dest == null) return true;
                // forward two from initial
                int startRow = p.getColor() == Color.WHITE ? 6 : 1;
                if (dx == 0 && dy == 2 * dir && from.getY() == startRow && dest == null) {
                    Position between = new Position(from.getX(), from.getY() + dir);
                    if (board.getPiece(between) == null) return true;
                }
                // capture
                if (Math.abs(dx) == 1 && dy == dir && dest != null && dest.getColor() != p.getColor()) return true;
                // en-passant
                if (Math.abs(dx) == 1 && dy == dir && dest == null && lastMove != null) {
                    Piece lastMoved = board.getPiece(lastMove.getTo());
                    if (lastMoved != null && lastMoved.getType() == PieceType.PAWN && lastMoved.getColor() != p.getColor()) {
                        if (Math.abs(lastMove.getFrom().getY() - lastMove.getTo().getY()) == 2 && lastMove.getTo().getX() == to.getX() && lastMove.getTo().getY() == from.getY()) {
                            return true;
                        }
                    }
                }
                return false;
        }
        return false;
    }

    private boolean slidingCheck(Board board, Position from, Position to, int adx, int ady) {
        int sx = Integer.signum(to.getX() - from.getX());
        int sy = Integer.signum(to.getY() - from.getY());
        int steps = Math.max(adx, ady);
        for (int i = 1; i < steps; i++) {
            Position p = new Position(from.getX() + sx * i, from.getY() + sy * i);
            if (board.getPiece(p) != null) return false;
        }
        return true;
    }

    private Color opposite(Color c) { return c == Color.WHITE ? Color.BLACK : Color.WHITE; }

    public boolean isSquareAttacked(Board board, Position square, Color byColor) {
        // iterate all pieces of byColor and see if they can attack square (using simplified rules)
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                Position p = new Position(x, y);
                Piece piece = board.getPiece(p);
                if (piece == null || piece.getColor() != byColor) continue;
                Move test = new Move(p, square);
                if (canAttack(board, piece, test)) return true;
            }
        }
        return false;
    }

    private boolean canAttack(Board board, Piece piece, Move move) {
        Position from = move.getFrom();
        Position to = move.getTo();
        int dx = to.getX() - from.getX();
        int dy = to.getY() - from.getY();
        int adx = Math.abs(dx);
        int ady = Math.abs(dy);
        switch (piece.getType()) {
            case PAWN:
                int dir = piece.getColor() == Color.WHITE ? -1 : 1;
                return adx == 1 && dy == dir;
            case KNIGHT:
                return (adx == 1 && ady == 2) || (adx == 2 && ady == 1);
            case BISHOP:
                if (adx == ady) return lineClear(board, from, to);
                return false;
            case ROOK:
                if (adx == 0 || ady == 0) return lineClear(board, from, to);
                return false;
            case QUEEN:
                if (adx == ady || adx == 0 || ady == 0) return lineClear(board, from, to);
                return false;
            case KING:
                return Math.max(adx, ady) == 1;
        }
        return false;
    }

    private boolean lineClear(Board board, Position from, Position to) {
        int sx = Integer.signum(to.getX() - from.getX());
        int sy = Integer.signum(to.getY() - from.getY());
        int steps = Math.max(Math.abs(to.getX() - from.getX()), Math.abs(to.getY() - from.getY()));
        for (int i = 1; i < steps; i++) {
            Position p = new Position(from.getX() + sx * i, from.getY() + sy * i);
            if (board.getPiece(p) != null) return false;
        }
        return true;
    }

    private boolean wouldBeInCheck(Board board, Position from, Position to, Color color) {
        Piece origFrom = board.getPiece(from);
        Piece origTo = board.getPiece(to);
        // make move
        board.setPiece(to, origFrom);
        board.setPiece(from, null);
        // find king position for color
        Position kingPos = findKingPos(board, color);
        boolean attacked = false;
        if (kingPos != null) attacked = isSquareAttacked(board, kingPos, opposite(color));
        // undo
        board.setPiece(from, origFrom);
        board.setPiece(to, origTo);
        return attacked;
    }

    private Position findKingPos(Board board, Color color) {
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                Position p = new Position(x, y);
                Piece pc = board.getPiece(p);
                if (pc != null && pc.getType() == PieceType.KING && pc.getColor() == color) return p;
            }
        }
        return null;
    }
}
