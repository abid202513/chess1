package com.example.chess.dto;

import com.example.chess.model.Color;

public class GameStateResponse {
    private String id;
    private String[][] board;
    private Color turn;
    private MoveDto[] moves;
    private boolean inCheck;
    private boolean checkmate;
    private Color winner;

    public static GameStateResponse fromGame(com.example.chess.model.Game g) {
        GameStateResponse r = new GameStateResponse();
        r.id = g.getId();
        r.board = g.getBoard().asStrings();
        r.turn = g.getTurn();

       
        if (g.getMoves() != null && !g.getMoves().isEmpty()) {
            java.util.List<MoveDto> out = new java.util.ArrayList<>();
            // temp board
            com.example.chess.model.Board temp = new com.example.chess.model.Board();
            com.example.chess.util.PieceFactory.setupInitial(temp);
            com.example.chess.move.FullMoveGenerator gen = new com.example.chess.move.FullMoveGenerator();
            com.example.chess.model.Move prevMove = null;
            boolean lastInCheck = false;
            boolean lastCheckmate = false;
            com.example.chess.model.Color lastMoverColor = null;
            for (com.example.chess.model.Move m : g.getMoves()) {
                boolean thisInCheck = false;
                boolean thisCheckmate = false;
                com.example.chess.model.Position from = m.getFrom();
                com.example.chess.model.Position to = m.getTo();
                com.example.chess.model.Piece mover = temp.getPiece(from);
                com.example.chess.model.Piece destBefore = temp.getPiece(to);

                String san = "";
                // castling
                if (mover != null && mover.getType() == com.example.chess.model.PieceType.KING && Math.abs(from.getX() - to.getX()) == 2) {
                    if (to.getX() == 6) san = "O-O"; else san = "O-O-O";
                } else {
                    // piece letter
                    String pieceLetter = "";
                    if (mover != null) {
                        switch (mover.getType()) {
                            case KING: pieceLetter = "K"; break;
                            case QUEEN: pieceLetter = "Q"; break;
                            case ROOK: pieceLetter = "R"; break;
                            case BISHOP: pieceLetter = "B"; break;
                            case KNIGHT: pieceLetter = "N"; break;
                            case PAWN: pieceLetter = ""; break;
                        }
                    }
                    boolean isCapture = (destBefore != null);
                    
                    if (mover != null && mover.getType() == com.example.chess.model.PieceType.PAWN && destBefore == null && from.getX() != to.getX()) {
                        isCapture = true;
                    }

                    // destination square
                    String destSq = squareName(to.getX(), to.getY());
                    // disambiguation for pieces (not pawns)
                    String disambig = "";
                    if (mover != null && mover.getType() != com.example.chess.model.PieceType.PAWN) {
                        java.util.List<com.example.chess.model.Position> others = new java.util.ArrayList<>();
                        for (int yy = 0; yy < 8; yy++) {
                            for (int xx = 0; xx < 8; xx++) {
                                com.example.chess.model.Position p2 = new com.example.chess.model.Position(xx, yy);
                                if (p2.equals(from)) continue;
                                com.example.chess.model.Piece pc = temp.getPiece(p2);
                                if (pc == null) continue;
                                if (pc.getColor() != mover.getColor()) continue;
                                if (pc.getType() != mover.getType()) continue;
                                com.example.chess.model.Move cand = new com.example.chess.model.Move(p2, to);
                                if (gen.isLegal(temp, cand, mover.getColor(), prevMove)) {
                                    others.add(p2);
                                }
                            }
                        }
                        if (!others.isEmpty()) {
                            // try file only
                            boolean fileUnique = true;
                            for (com.example.chess.model.Position p : others) if (p.getX() == from.getX()) { fileUnique = false; break; }
                            if (fileUnique) {
                                disambig = String.valueOf((char)('a' + from.getX()));
                            } else {
                                // try rank only
                                boolean rankUnique = true;
                                for (com.example.chess.model.Position p : others) if (p.getY() == from.getY()) { rankUnique = false; break; }
                                if (rankUnique) {
                                    disambig = String.valueOf(8 - from.getY());
                                } else {
                                    disambig = String.valueOf((char)('a' + from.getX())) + (8 - from.getY());
                                }
                            }
                        }
                    }

                    if (mover != null && mover.getType() == com.example.chess.model.PieceType.PAWN) {
                        if (isCapture) {
                            char file = (char)('a' + from.getX());
                            san = file + "x" + destSq;
                        } else {
                            san = destSq;
                        }
                        // promotion handled during move apply (auto-queen)
                        if ((mover.getColor() == com.example.chess.model.Color.WHITE && to.getY() == 0) || (mover.getColor() == com.example.chess.model.Color.BLACK && to.getY() == 7)) {
                            san += "=Q";
                        }
                    } else {
                        san = pieceLetter + disambig + (isCapture ? "x" : "") + destSq;
                    }
                }

                // apply the move on temp board with the same special handling as game service
                // en-passant capture
                if (mover != null && mover.getType() == com.example.chess.model.PieceType.PAWN && temp.getPiece(to) == null && from.getX() != to.getX()) {
                    int capY = from.getY();
                    com.example.chess.model.Position capPos = new com.example.chess.model.Position(to.getX(), capY);
                    temp.setPiece(capPos, null);
                }
                // move
                temp.setPiece(to, mover);
                temp.setPiece(from, null);
                // castling rook move
                if (mover != null && mover.getType() == com.example.chess.model.PieceType.KING && Math.abs(from.getX() - to.getX()) == 2) {
                    if (to.getX() == 6) {
                        com.example.chess.model.Position rookFrom = new com.example.chess.model.Position(7, from.getY());
                        com.example.chess.model.Position rookTo = new com.example.chess.model.Position(5, from.getY());
                        com.example.chess.model.Piece rook = temp.getPiece(rookFrom);
                        temp.setPiece(rookTo, rook);
                        temp.setPiece(rookFrom, null);
                    } else if (to.getX() == 2) {
                        com.example.chess.model.Position rookFrom = new com.example.chess.model.Position(0, from.getY());
                        com.example.chess.model.Position rookTo = new com.example.chess.model.Position(3, from.getY());
                        com.example.chess.model.Piece rook = temp.getPiece(rookFrom);
                        temp.setPiece(rookTo, rook);
                        temp.setPiece(rookFrom, null);
                    }
                }
                // promotion handled by service; assume pawn becomes queen

                // check detection: is opponent king attacked by mover color?
                if (mover != null) {
                    com.example.chess.model.Color opp = mover.getColor() == com.example.chess.model.Color.WHITE ? com.example.chess.model.Color.BLACK : com.example.chess.model.Color.WHITE;
                    // find king position
                    com.example.chess.model.Position kingPos = null;
                    for (int yy = 0; yy < 8; yy++) for (int xx = 0; xx < 8; xx++) {
                        com.example.chess.model.Piece pc = temp.getPiece(new com.example.chess.model.Position(xx, yy));
                        if (pc != null && pc.getType() == com.example.chess.model.PieceType.KING && pc.getColor() == opp) kingPos = new com.example.chess.model.Position(xx, yy);
                    }
                        if (kingPos != null) {
                            boolean isCheck = gen.isSquareAttacked(temp, kingPos, mover.getColor());
                            if (isCheck) {
                                // check whether opponent has any legal move to escape
                                boolean hasEscape = false;
                                com.example.chess.model.Color oppColor = mover.getColor() == com.example.chess.model.Color.WHITE ? com.example.chess.model.Color.BLACK : com.example.chess.model.Color.WHITE;
                                for (int oy = 0; oy < 8 && !hasEscape; oy++) {
                                    for (int ox = 0; ox < 8 && !hasEscape; ox++) {
                                        com.example.chess.model.Position from2 = new com.example.chess.model.Position(ox, oy);
                                        com.example.chess.model.Piece pc = temp.getPiece(from2);
                                        if (pc == null || pc.getColor() != oppColor) continue;
                                        for (int ty = 0; ty < 8 && !hasEscape; ty++) {
                                            for (int tx = 0; tx < 8 && !hasEscape; tx++) {
                                                com.example.chess.model.Position to2 = new com.example.chess.model.Position(tx, ty);
                                                com.example.chess.model.Move cand = new com.example.chess.model.Move(from2, to2);
                                                if (!gen.isLegal(temp, cand, oppColor, m)) continue;
                                                // simulate on a copy
                                                com.example.chess.model.Board sim = temp.copy();
                                                com.example.chess.model.Piece mover2 = sim.getPiece(from2);
                                                com.example.chess.model.Piece destBefore2 = sim.getPiece(to2);
                                                // en-passant capture
                                                if (mover2 != null && mover2.getType() == com.example.chess.model.PieceType.PAWN && destBefore2 == null && from2.getX() != to2.getX()) {
                                                    com.example.chess.model.Position capPos = new com.example.chess.model.Position(to2.getX(), from2.getY());
                                                    sim.setPiece(capPos, null);
                                                }
                                                // move
                                                sim.setPiece(to2, mover2);
                                                sim.setPiece(from2, null);
                                                // castling rook move
                                                if (mover2 != null && mover2.getType() == com.example.chess.model.PieceType.KING && Math.abs(from2.getX() - to2.getX()) == 2) {
                                                    if (to2.getX() == 6) {
                                                        com.example.chess.model.Position rookFrom = new com.example.chess.model.Position(7, from2.getY());
                                                        com.example.chess.model.Position rookTo = new com.example.chess.model.Position(5, from2.getY());
                                                        com.example.chess.model.Piece rook = sim.getPiece(rookFrom);
                                                        sim.setPiece(rookTo, rook);
                                                        sim.setPiece(rookFrom, null);
                                                    } else if (to2.getX() == 2) {
                                                        com.example.chess.model.Position rookFrom = new com.example.chess.model.Position(0, from2.getY());
                                                        com.example.chess.model.Position rookTo = new com.example.chess.model.Position(3, from2.getY());
                                                        com.example.chess.model.Piece rook = sim.getPiece(rookFrom);
                                                        sim.setPiece(rookTo, rook);
                                                        sim.setPiece(rookFrom, null);
                                                    }
                                                }
                                                // find opp king position
                                                com.example.chess.model.Position kingPosOpp = null;
                                                for (int yy = 0; yy < 8; yy++) for (int xx = 0; xx < 8; xx++) {
                                                    com.example.chess.model.Piece pcc = sim.getPiece(new com.example.chess.model.Position(xx, yy));
                                                    if (pcc != null && pcc.getType() == com.example.chess.model.PieceType.KING && pcc.getColor() == oppColor) kingPosOpp = new com.example.chess.model.Position(xx, yy);
                                                }
                                                if (kingPosOpp != null) {
                                                    // if king is NOT attacked after this candidate, opponent can escape
                                                    if (!gen.isSquareAttacked(sim, kingPosOpp, mover.getColor())) {
                                                        hasEscape = true;
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (hasEscape) {
                                    san += "+";
                                    thisInCheck = true;
                                    thisCheckmate = false;
                                } else {
                                    san += "#";
                                    thisInCheck = false;
                                    thisCheckmate = true;
                                }
                            }
                        }
                }

                MoveDto dto = new MoveDto(from.getX(), from.getY(), to.getX(), to.getY());
                dto.setSan(san);
                out.add(dto);
                prevMove = m;
                // record the mover color for this move (used to compute winner/check state)
                if (mover != null) lastMoverColor = mover.getColor();
                // store the check/checkmate flags for the most recent move
                lastInCheck = thisInCheck;
                lastCheckmate = thisCheckmate;
            }
            r.moves = out.toArray(new MoveDto[0]);
            // after processing moves, set check/checkmate/winner based on the last move
            r.inCheck = lastInCheck;
            r.checkmate = lastCheckmate;
            r.winner = lastCheckmate ? lastMoverColor : null;
        }
        return r;
    }

    private static String squareName(int x, int y) {
        char file = (char)('a' + x);
        int rank = 8 - y;
        return String.valueOf(file) + rank;
    }

    public String getId() { return id; }
    public String[][] getBoard() { return board; }
    public Color getTurn() { return turn; }
    public boolean isInCheck() { return inCheck; }
    public boolean isCheckmate() { return checkmate; }
    public Color getWinner() { return winner; }
}
