package com.example.chess.model;

public class Move {

    private final Position from;
    private final Position to;

    // ===== SPECIAL MOVE FLAGS =====
    private boolean enPassant = false;
    private PieceType promotion = null;

    public Move(Position from, Position to) {
        this.from = from;
        this.to = to;
    }

    public Position getFrom() {
        return from;
    }

    public Position getTo() {
        return to;
    }

    // ===== EN PASSANT =====
    public boolean isEnPassant() {
        return enPassant;
    }

    public void setEnPassant(boolean enPassant) {
        this.enPassant = enPassant;
    }

    // ===== PROMOTION =====
    public PieceType getPromotion() {
        return promotion;
    }

    public void setPromotion(PieceType promotion) {
        this.promotion = promotion;
    }
}
