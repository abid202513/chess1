package com.example.chess.model;

public class Game {
    private final String id;
    private final Board board;
    private Color turn;
    private Move lastMove;
    private java.util.List<Move> moves = new java.util.ArrayList<>();
    public Game(String id, Board board, Color turn) {
        this.id = id;
        this.board = board;
        this.turn = turn;
    }

    public String getId() {
        return id;
    }

    public Board getBoard() {
        return board;
    }

    
    public java.util.List<Move> getMoves() { return moves; }
    public void addMove(Move m) { this.moves.add(m); }
    public Move getLastMove() { return lastMove; }
    public void setLastMove(Move lastMove) { this.lastMove = lastMove; }

    public Color getTurn() {
        return turn;
    }

    public void setTurn(Color turn) {
        this.turn = turn;
    }
}
