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
        if (p == null || p.getColor() != turn) return false;

        Piece dest = board.getPiece(to);
        if (dest != null && dest.getColor() == p.getColor()) return false;

        int dx = to.getX() - from.getX();
        int dy = to.getY() - from.getY();
        int adx = Math.abs(dx);
        int ady = Math.abs(dy);

        boolean legal = false;

        switch (p.getType()) {

            case KING:
                // normal move
                if (Math.max(adx, ady) == 1) {
                    legal = true;
                    break;
                }

                // castling
                if (ady == 0 && adx == 2) {
                    int y = from.getY();
                    Color c = p.getColor();

                    if (isSquareAttacked(board, from, opposite(c))) return false;

                    // kingside
                    if (dx > 0) {
                        if ((c == Color.WHITE && board.whiteKingMoved) ||
                            (c == Color.BLACK && board.blackKingMoved)) return false;

                        if ((c == Color.WHITE && board.whiteRookHMoved) ||
                            (c == Color.BLACK && board.blackRookHMoved)) return false;

                        Position rookPos = new Position(7, y);
                        Piece rook = board.getPiece(rookPos);
                        if (rook == null || rook.getType() != PieceType.ROOK) return false;

                        if (board.getPiece(new Position(5, y)) != null) return false;
                        if (board.getPiece(new Position(6, y)) != null) return false;

                        if (isSquareAttacked(board, new Position(5, y), opposite(c))) return false;
                        if (isSquareAttacked(board, new Position(6, y), opposite(c))) return false;

                        legal = true;
                    }
                    // queenside
                    else {
                        if ((c == Color.WHITE && board.whiteKingMoved) ||
                            (c == Color.BLACK && board.blackKingMoved)) return false;

                        if ((c == Color.WHITE && board.whiteRookAMoved) ||
                            (c == Color.BLACK && board.blackRookAMoved)) return false;

                        Position rookPos = new Position(0, y);
                        Piece rook = board.getPiece(rookPos);
                        if (rook == null || rook.getType() != PieceType.ROOK) return false;

                        if (board.getPiece(new Position(1, y)) != null) return false;
                        if (board.getPiece(new Position(2, y)) != null) return false;
                        if (board.getPiece(new Position(3, y)) != null) return false;

                        if (isSquareAttacked(board, new Position(3, y), opposite(c))) return false;
                        if (isSquareAttacked(board, new Position(2, y), opposite(c))) return false;

                        legal = true;
                    }
                }
                break;

            case QUEEN:
                if (adx == ady || adx == 0 || ady == 0)
                    legal = slidingClear(board, from, to);
                break;

            case ROOK:
                if (adx == 0 || ady == 0)
                    legal = slidingClear(board, from, to);
                break;

            case BISHOP:
                if (adx == ady)
                    legal = slidingClear(board, from, to);
                break;

            case KNIGHT:
                legal = (adx == 1 && ady == 2) || (adx == 2 && ady == 1);
                break;

            case PAWN:
                int dir = p.getColor() == Color.WHITE ? -1 : 1;
                int startRow = p.getColor() == Color.WHITE ? 6 : 1;

                // forward
                if (dx == 0 && dy == dir && dest == null)
                    legal = true;

                // double forward
                if (dx == 0 && dy == 2 * dir && from.getY() == startRow && dest == null) {
                    Position mid = new Position(from.getX(), from.getY() + dir);
                    if (board.getPiece(mid) == null)
                        legal = true;
                }

                // capture
                if (adx == 1 && dy == dir && dest != null && dest.getColor() != p.getColor())
                    legal = true;

                // en-passant
                if (adx == 1 && dy == dir && dest == null && lastMove != null) {
                    Piece lastPawn = board.getPiece(lastMove.getTo());
                    if (lastPawn != null && lastPawn.getType() == PieceType.PAWN &&
                        lastPawn.getColor() != p.getColor()) {

                        if (Math.abs(lastMove.getFrom().getY() - lastMove.getTo().getY()) == 2 &&
                            lastMove.getTo().getX() == to.getX() &&
                            lastMove.getTo().getY() == from.getY()) {

                            move.setEnPassant(true);
                            legal = true;
                        }
                    }
                }

                // promotion hook
                if (legal &&
                    ((p.getColor() == Color.WHITE && to.getY() == 0) ||
                     (p.getColor() == Color.BLACK && to.getY() == 7))) {
                    move.setPromotion(PieceType.QUEEN);
                }
                break;
        }

        if (!legal) return false;

        // FINAL KING SAFETY CHECK (CRITICAL)
        return !wouldBeInCheck(board, from, to, p.getColor());
    }

    /* ================= HELPER METHODS ================= */

    private boolean slidingClear(Board board, Position from, Position to) {
        int sx = Integer.signum(to.getX() - from.getX());
        int sy = Integer.signum(to.getY() - from.getY());
        int steps = Math.max(Math.abs(to.getX() - from.getX()), Math.abs(to.getY() - from.getY()));

        for (int i = 1; i < steps; i++) {
            Position p = new Position(from.getX() + sx * i, from.getY() + sy * i);
            if (board.getPiece(p) != null) return false;
        }
        return true;
    }

    private Color opposite(Color c) {
        return c == Color.WHITE ? Color.BLACK : Color.WHITE;
    }

    public boolean isSquareAttacked(Board board, Position sq, Color byColor) {
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                Position p = new Position(x, y);
                Piece piece = board.getPiece(p);
                if (piece == null || piece.getColor() != byColor) continue;
                if (canAttack(board, piece, p, sq)) return true;
            }
        }
        return false;
    }

    private boolean canAttack(Board board, Piece piece, Position from, Position to) {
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
                return adx == ady && slidingClear(board, from, to);
            case ROOK:
                return (adx == 0 || ady == 0) && slidingClear(board, from, to);
            case QUEEN:
                return (adx == ady || adx == 0 || ady == 0) && slidingClear(board, from, to);
            case KING:
                return Math.max(adx, ady) == 1;
        }
        return false;
    }

    private boolean wouldBeInCheck(Board board, Position from, Position to, Color color) {
        Piece a = board.getPiece(from);
        Piece b = board.getPiece(to);

        board.setPiece(to, a);
        board.setPiece(from, null);

        Position king = findKing(board, color);
        boolean check = king != null && isSquareAttacked(board, king, opposite(color));

        board.setPiece(from, a);
        board.setPiece(to, b);

        return check;
    }

    private Position findKing(Board board, Color color) {
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) {
                Position p = new Position(x, y);
                Piece pc = board.getPiece(p);
                if (pc != null && pc.getType() == PieceType.KING && pc.getColor() == color)
                    return p;
            }
        return null;
    }
}
