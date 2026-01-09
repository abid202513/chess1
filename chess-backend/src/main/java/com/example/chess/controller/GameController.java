package com.example.chess.controller;

import com.example.chess.dto.GameStateResponse;
import com.example.chess.dto.MoveRequest;
import com.example.chess.service.GameService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/game")
@CrossOrigin(origins = "*")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @PostMapping("/new")
    public ResponseEntity<String> newGame() {
        String id = gameService.createNewGame();
        return ResponseEntity.ok(id);
    }

    @GetMapping("/{id}/state")
    public ResponseEntity<GameStateResponse> state(@PathVariable String id) {
        GameStateResponse resp = gameService.getGameState(id);
        if (resp == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/{id}/move")
    public ResponseEntity<GameStateResponse> move(@PathVariable String id, @RequestBody MoveRequest req) {
        GameStateResponse resp = gameService.applyMove(id, req);
        if (resp == null) return ResponseEntity.badRequest().build();
        return ResponseEntity.ok(resp);
    }

    @GetMapping("/{id}/moves")
    public ResponseEntity<java.util.List<com.example.chess.dto.MoveDto>> moves(@PathVariable String id) {
        java.util.List<com.example.chess.dto.MoveDto> list = gameService.getMoves(id);
        if (list == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(list);
    }

    @PostMapping("/{id}/legal")
    public ResponseEntity<java.util.List<com.example.chess.dto.MoveDto>> legal(@PathVariable String id, @RequestBody com.example.chess.dto.MoveDto pos) {
        java.util.List<com.example.chess.dto.MoveDto> list = gameService.legalMoves(id, pos.getFromX(), pos.getFromY());
        if (list == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(list);
    }

    @PostMapping("/{id}/reset")
    public ResponseEntity<Void> reset(@PathVariable String id) {
        boolean ok = gameService.resetGame(id);
        if (!ok) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/save")
    public ResponseEntity<String> save(@PathVariable String id) {
        String path = gameService.saveGame(id);
        if (path == null) return ResponseEntity.status(500).build();
        return ResponseEntity.ok(path);
    }
}
