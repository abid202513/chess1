package com.example.chess.service;

import com.example.chess.dto.GameStateResponse;
import com.example.chess.dto.MoveRequest;
import com.example.chess.model.*;
import com.example.chess.move.MoveGenerator;
import com.example.chess.move.SimpleMoveGenerator;
import com.example.chess.util.PieceFactory;
import org.springframework.stereotype.Service;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class GameService {

    private final Map<String, Game> games = new ConcurrentHashMap<>();
    private final MoveGenerator generator = new com.example.chess.move.FullMoveGenerator();
    private final SimpMessagingTemplate messaging;

    public GameService(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    public String createNewGame() {
        String id = UUID.randomUUID().toString();
        Board board = new Board();
        PieceFactory.setupInitial(board);
        Game game = new Game(id, board, Color.WHITE);
        games.put(id, game);
        return id;
    }

    public GameStateResponse getGameState(String id) {
        Game g = games.get(id);
        if (g == null) return null;
        return GameStateResponse.fromGame(g);
    }

    public GameStateResponse applyMove(String id, MoveRequest req) {
        Game g = games.get(id);
        if (g == null) return null;

        Move m = new Move(new Position(req.getFromX(), req.getFromY()), new Position(req.getToX(), req.getToY()));
        boolean ok = generator.isLegal(g.getBoard(), m, g.getTurn(), g.getLastMove());
        if (!ok) return null;

        // perform move with special handling
        Piece p = g.getBoard().getPiece(m.getFrom());
        Piece dest = g.getBoard().getPiece(m.getTo());

        // en-passant capture
        if (p.getType() == PieceType.PAWN && dest == null && m.getFrom().getX() != m.getTo().getX()) {
            // captured pawn is behind the to-square
            int capY = m.getFrom().getY();
            Position capPos = new Position(m.getTo().getX(), capY);
            g.getBoard().setPiece(capPos, null);
        }

        // move piece
        g.getBoard().setPiece(m.getTo(), p);
        g.getBoard().setPiece(m.getFrom(), null);

        // castling: if king moved two squares, move rook accordingly
        if (p.getType() == PieceType.KING && Math.abs(m.getTo().getX() - m.getFrom().getX()) == 2) {
            // kingside or queenside
            if (m.getTo().getX() == 6) { // kingside
                Position rookFrom = new Position(7, m.getFrom().getY());
                Position rookTo = new Position(5, m.getFrom().getY());
                Piece rook = g.getBoard().getPiece(rookFrom);
                g.getBoard().setPiece(rookTo, rook);
                g.getBoard().setPiece(rookFrom, null);
            } else if (m.getTo().getX() == 2) { // queenside
                Position rookFrom = new Position(0, m.getFrom().getY());
                Position rookTo = new Position(3, m.getFrom().getY());
                Piece rook = g.getBoard().getPiece(rookFrom);
                g.getBoard().setPiece(rookTo, rook);
                g.getBoard().setPiece(rookFrom, null);
            }
        }

        // promotion: auto-promote to queen
        if (p.getType() == PieceType.PAWN) {
            if ((p.getColor() == Color.WHITE && m.getTo().getY() == 0) || (p.getColor() == Color.BLACK && m.getTo().getY() == 7)) {
                g.getBoard().setPiece(m.getTo(), new Piece(PieceType.QUEEN, p.getColor()));
            }
        }

        g.setLastMove(m);
        g.addMove(m);
        g.setTurn(g.getTurn() == Color.WHITE ? Color.BLACK : Color.WHITE);

        // publish updated game state to subscribed websocket clients
        try {
            com.example.chess.dto.GameStateResponse resp = GameStateResponse.fromGame(g);
            messaging.convertAndSend("/topic/game." + id, resp);
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        return GameStateResponse.fromGame(g);
    }

    public java.util.List<com.example.chess.dto.MoveDto> getMoves(String id) {
        Game g = games.get(id);
        if (g == null) return null;
        java.util.List<com.example.chess.dto.MoveDto> out = new java.util.ArrayList<>();
        for (Move m : g.getMoves()) out.add(new com.example.chess.dto.MoveDto(m.getFrom().getX(), m.getFrom().getY(), m.getTo().getX(), m.getTo().getY()));
        return out;
    }

    public java.util.List<com.example.chess.dto.MoveDto> legalMoves(String id, int x, int y) {
        Game g = games.get(id);
        if (g == null) return null;
        Position from = new Position(x, y);
        Piece p = g.getBoard().getPiece(from);
        if (p == null) return java.util.Collections.emptyList();
        java.util.List<com.example.chess.dto.MoveDto> out = new java.util.ArrayList<>();
        for (int ty = 0; ty < 8; ty++) {
            for (int tx = 0; tx < 8; tx++) {
                Move mv = new Move(from, new Position(tx, ty));
                if (generator.isLegal(g.getBoard(), mv, p.getColor(), g.getLastMove())) {
                    out.add(new com.example.chess.dto.MoveDto(x, y, tx, ty));
                }
            }
        }
        return out;
    }

    public boolean resetGame(String id) {
        Game g = games.get(id);
        if (g == null) return false;
        Board board = new Board();
        PieceFactory.setupInitial(board);
        // reflect in existing Game object
        g.getBoard().asStrings(); // noop to access
        // replace board squares
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                g.getBoard().setPiece(new Position(x, y), board.getPiece(new Position(x, y)));
            }
        }
        g.getMoves().clear();
        g.setLastMove(null);
        g.setTurn(Color.WHITE);
        return true;
    }

    public String saveGame(String id) {
        Game g = games.get(id);
        if (g == null) return null;
        try {
            ObjectMapper mapper = new ObjectMapper();
            Path dir = Paths.get("c:/Users/user/Desktop/chess game/chess-backend/saved");
            if (!Files.exists(dir)) Files.createDirectories(dir);
            Path file = dir.resolve(id + ".json");
            String json = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(GameStateResponse.fromGame(g));
            Files.write(file, json.getBytes(StandardCharsets.UTF_8));
            return file.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
