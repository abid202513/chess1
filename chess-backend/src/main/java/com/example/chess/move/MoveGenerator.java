package com.example.chess.move;

import com.example.chess.model.Board;
import com.example.chess.model.Move;
import com.example.chess.model.Color;

public interface MoveGenerator {
    boolean isLegal(Board board, Move move, Color turn);

    default boolean isLegal(Board board, Move move, Color turn, Move lastMove) {
        return isLegal(board, move, turn);
    }
}
