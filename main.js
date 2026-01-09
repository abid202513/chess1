// Move history for undo/redo
let moveHistory = [];
let redoHistory = [];

// Helper to get piece color
function getPieceColor(piece) {
  if (!piece) return null;
  return piece.startsWith('w_') ? 'w' : 'b';
}

// Track whose turn it is
let currentTurn = 'w';

// Check if a move is legal for the selected piece
function isLegalMove(fromRow, fromCol, toRow, toCol, piece) {
  if (!piece) return false;
  const color = getPieceColor(piece);
  const target = board[toRow][toCol];
  if (target && getPieceColor(target) === color) return false; // can't capture own piece
  const dr = toRow - fromRow;
  const dc = toCol - fromCol;
  switch (piece.slice(2)) {
    case 'pawn': {
      const dir = color === 'w' ? -1 : 1;
      // Move forward
      if (dc === 0 && !target) {
        if (dr === dir) return true;
        // First move can go two squares
        if ((color === 'w' && fromRow === 6 || color === 'b' && fromRow === 1) && dr === 2 * dir && !board[fromRow + dir][fromCol]) return true;
      }
      // Capture
      if (Math.abs(dc) === 1 && dr === dir && target && getPieceColor(target) !== color) return true;
      return false;
    }
    case 'rook': {
      if (dr !== 0 && dc !== 0) return false;
      // Check path is clear
      const stepR = dr === 0 ? 0 : dr / Math.abs(dr);
      const stepC = dc === 0 ? 0 : dc / Math.abs(dc);
      let r = fromRow + stepR, c = fromCol + stepC;
      while (r !== toRow || c !== toCol) {
        if (board[r][c]) return false;
        r += stepR; c += stepC;
      }
      return true;
    }
    case 'knight': {
      return (Math.abs(dr) === 2 && Math.abs(dc) === 1) || (Math.abs(dr) === 1 && Math.abs(dc) === 2);
    }
    case 'bishop': {
      if (Math.abs(dr) !== Math.abs(dc)) return false;
      const stepR = dr / Math.abs(dr);
      const stepC = dc / Math.abs(dc);
      let r = fromRow + stepR, c = fromCol + stepC;
      while (r !== toRow && c !== toCol) {
        if (board[r][c]) return false;
        r += stepR; c += stepC;
      }
      return true;
    }
    case 'queen': {
      if (dr === 0 || dc === 0) {
        // Rook-like
        const stepR = dr === 0 ? 0 : dr / Math.abs(dr);
        const stepC = dc === 0 ? 0 : dc / Math.abs(dc);
        let r = fromRow + stepR, c = fromCol + stepC;
        while (r !== toRow || c !== toCol) {
          if (board[r][c]) return false;
          r += stepR; c += stepC;
        }
        return true;
      } else if (Math.abs(dr) === Math.abs(dc)) {
        // Bishop-like
        const stepR = dr / Math.abs(dr);
        const stepC = dc / Math.abs(dc);
        let r = fromRow + stepR, c = fromCol + stepC;
        while (r !== toRow && c !== toCol) {
          if (board[r][c]) return false;
          r += stepR; c += stepC;
        }
        return true;
      }
      return false;
    }
    case 'king': {
      return Math.abs(dr) <= 1 && Math.abs(dc) <= 1;
    }
    default:
      return false;
  }
}
const canvas = document.getElementById('chessBoard');
const ctx = canvas.getContext('2d');
const tileSize = 60;

let selectedPiece = null;
let selectedPos = null;
let possibleMoves = [];

// List of all piece types used in the game
const pieceTypes = [
  'w_pawn', 'w_rook', 'w_knight', 'w_bishop', 'w_queen', 'w_king',
  'b_pawn', 'b_rook', 'b_knight', 'b_bishop', 'b_queen', 'b_king'
];

// Preload images
const pieceImages = {};
let imagesLoaded = 0;

function preloadImages(callback) {
  let totalImages = pieceTypes.length;
  let errors = 0;
  pieceTypes.forEach(type => {
    const img = new Image();
    img.src = `assets/pieces/${type}.png`;
    img.onload = () => {
      imagesLoaded++;
      if (imagesLoaded + errors === totalImages) {
        callback();
      }
    };
    img.onerror = () => {
      errors++;
      console.error(`Failed to load image: assets/pieces/${type}.png`);
      if (imagesLoaded + errors === totalImages) {
        callback();
      }
    };
    pieceImages[type] = img;
  });
}

  // Convert server piece string (e.g. "W_KING") to client key (e.g. "w_king")
  function serverPieceToClient(s) {
    if (!s) return null;
    return s.toLowerCase();
  }

  // Backend API
  const API_BASE = 'http://localhost:8081/api/game';
  let gameId = null;

  async function createGame() {
    try {
      const res = await fetch(`${API_BASE}/new`, { method: 'POST' });
      const id = await res.text();
      gameId = id;
      await fetchState();
    } catch (e) {
      console.error('Failed to create game', e);
      alert('Failed to contact backend. Is it running on port 8081?');
    }
  }

  async function fetchState() {
    if (!gameId) return;
    try {
      const res = await fetch(`${API_BASE}/${gameId}/state`);
      if (!res.ok) throw new Error('state fetch failed');
      const json = await res.json();
      const srvBoard = json.board; // [y][x]
      for (let r = 0; r < 8; r++) {
        for (let c = 0; c < 8; c++) {
          board[r][c] = serverPieceToClient(srvBoard[r][c]);
        }
      }
      currentTurn = json.turn && json.turn.toLowerCase().startsWith('w') ? 'w' : 'b';
      // render move list
      renderMoveList(json.moves || []);
      drawBoard();
      drawPieces();
    } catch (e) {
      console.error('Failed to fetch state', e);
    }
  }

function renderMoveList(moves) {
  const ol = document.getElementById('moveList');
  ol.innerHTML = '';
  // Use SAN if available; group into move numbers
  for (let i = 0; i < moves.length; i += 2) {
    const moveNum = Math.floor(i / 2) + 1;
    const white = moves[i];
    const black = moves[i+1];
    const li = document.createElement('li');
    const w = white ? (white.san || (white.fromX+","+white.fromY+"→"+white.toX+","+white.toY)) : '';
    const b = black ? (black.san || (black.fromX+","+black.fromY+"→"+black.toX+","+black.toY)) : '';
    li.textContent = `${moveNum}. ${w}${black ? '  ' + b : ''}`;
    ol.appendChild(li);
  }
}

function squareName(x, y) {
  const file = String.fromCharCode('a'.charCodeAt(0) + x);
  const rank = 8 - y;
  return `${file}${rank}`;
}

  async function applyMoveToServer(fromRow, fromCol, toRow, toCol) {
    if (!gameId) {
      alert('No game id. Try reloading.');
      return false;
    }
    try {
      const body = { fromX: fromCol, fromY: fromRow, toX: toCol, toY: toRow };
      const res = await fetch(`${API_BASE}/${gameId}/move`, {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
      });
      if (!res.ok) return false;
      const json = await res.json();
      const srvBoard = json.board;
      for (let r = 0; r < 8; r++) {
        for (let c = 0; c < 8; c++) {
          board[r][c] = serverPieceToClient(srvBoard[r][c]);
        }
      }
      currentTurn = json.turn && json.turn.toLowerCase().startsWith('w') ? 'w' : 'b';
      drawBoard();
      drawPieces();
      return true;
    } catch (e) {
      console.error('Error applying move', e);
      return false;
    }
  }

  // Prev/Next history buttons (centralized)
  document.getElementById('prevMoveBtn').addEventListener('click', () => {
    if (moveHistory.length > 0) {
      // Save current state for redo
      redoHistory.push({ board: board.map(row => row.slice()), turn: currentTurn });
      const last = moveHistory.pop();
      for (let r = 0; r < 8; r++) {
        for (let c = 0; c < 8; c++) {
          board[r][c] = last.board[r][c];
        }
      }
      currentTurn = last.turn;
      selectedPiece = null;
      selectedPos = null;
      drawBoard();
      drawPieces();
    }
  });

  // Next move button logic
  document.getElementById('nextMoveBtn').addEventListener('click', () => {
    if (redoHistory.length > 0) {
      // Save current state for undo
      moveHistory.push({ board: board.map(row => row.slice()), turn: currentTurn });
      const next = redoHistory.pop();
      for (let r = 0; r < 8; r++) {
        for (let c = 0; c < 8; c++) {
          board[r][c] = next.board[r][c];
        }
      }
      currentTurn = next.turn;
      selectedPiece = null;
      selectedPos = null;
      drawBoard();
      drawPieces();
    }
  });

  // Reset and Save buttons
  document.getElementById('resetBtn').addEventListener('click', async () => {
    if (!gameId) return alert('No game');
    const res = await fetch(`${API_BASE}/${gameId}/reset`, { method: 'POST' });
    if (!res.ok) return alert('Reset failed');
    await fetchState();
  });

  document.getElementById('saveBtn').addEventListener('click', async () => {
    if (!gameId) return alert('No game');
    const res = await fetch(`${API_BASE}/${gameId}/save`, { method: 'POST' });
    if (!res.ok) return alert('Save failed');
    const path = await res.text();
    alert('Saved to: ' + path);
  });

function drawBoard() {
  for (let row = 0; row < 8; row++) {
    for (let col = 0; col < 8; col++) {
      ctx.fillStyle = (row + col) % 2 === 0 ? '#f0d9b5' : '#b58863';
      ctx.fillRect(col * tileSize, row * tileSize, tileSize, tileSize);
      // Fancy highlight for selected square
      if (selectedPos && selectedPos.row === row && selectedPos.col === col) {
        ctx.save();
        // Glowing border
        ctx.shadowColor = 'rgba(255, 0, 0, 0.7)';
        ctx.shadowBlur = 16;
        ctx.strokeStyle = 'rgba(255, 0, 0, 0.9)';
        ctx.lineWidth = 6;
        ctx.strokeRect(col * tileSize + 3, row * tileSize + 3, tileSize - 6, tileSize - 6);
        ctx.shadowBlur = 0;
        // Semi-transparent overlay
        ctx.fillStyle = 'rgba(255, 0, 0, 0.18)';
        ctx.fillRect(col * tileSize, row * tileSize, tileSize, tileSize);
        ctx.restore();
      }
      // Highlight possible moves
      if (possibleMoves && possibleMoves.find(m => m.toY === row && m.toX === col)) {
        ctx.save();
        ctx.fillStyle = 'rgba(0, 200, 0, 0.28)';
        ctx.beginPath();
        ctx.arc(col * tileSize + tileSize/2, row * tileSize + tileSize/2, 12, 0, Math.PI*2);
        ctx.fill();
        ctx.restore();
      }
    }
  }
}

function drawPieces() {
  for (let row = 0; row < 8; row++) {
    for (let col = 0; col < 8; col++) {
      const piece = board[row][col];
      if (piece && pieceImages[piece]) {
        ctx.drawImage(pieceImages[piece], col * tileSize, row * tileSize, tileSize, tileSize);
      }
    }
  }
}

canvas.addEventListener('click', (e) => {
  const col = Math.floor(e.offsetX / tileSize);
  const row = Math.floor(e.offsetY / tileSize);
  handleClick(row, col);
});


function handleClick(row, col) {
  const piece = board[row][col];
  if (selectedPiece) {
    // Try to move to the clicked square (server-authoritative)
    if ((row !== selectedPos.row || col !== selectedPos.col) && getPieceColor(selectedPiece) === currentTurn) {
      // Save current board state for undo
      moveHistory.push({ board: board.map(r => r.slice()), turn: currentTurn });
      // Clear redo history on new move
      redoHistory = [];
      // Ask server to apply move; server will return updated board
      applyMoveToServer(selectedPos.row, selectedPos.col, row, col).then(ok => {
        if (!ok) {
          // revert local snapshot if move rejected
          const prev = moveHistory.pop();
          if (prev) {
            for (let r = 0; r < 8; r++) {
              for (let c = 0; c < 8; c++) {
                board[r][c] = prev.board[r][c];
              }
            }
            currentTurn = prev.turn;
            drawBoard(); drawPieces();
          }
          alert('Illegal move according to server');
        }
      });
    }
    selectedPiece = null;
    selectedPos = null;
    possibleMoves = [];
    drawBoard();
    drawPieces();
  } else if (piece && getPieceColor(piece) === currentTurn) {
    // Select the piece (only if it's your turn)
    selectedPiece = piece;
    selectedPos = { row, col };
    // ask server for legal moves for this piece
    if (gameId) {
      fetch(`${API_BASE}/${gameId}/legal`, { method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify({ fromX: col, fromY: row }) })
        .then(r => r.ok ? r.json() : [])
        .then(list => { possibleMoves = list || []; drawBoard(); drawPieces(); })
        .catch(e => { console.error('legal moves error', e); possibleMoves = []; drawBoard(); drawPieces(); });
    } else {
      possibleMoves = [];
      drawBoard();
      drawPieces();
    }
  } else {
    // If a piece is selected, highlight the board
    drawBoard();
    drawPieces();
  }
}


// Always draw the board first so it's visible even if images fail
drawBoard();
// Preload images, then draw pieces
preloadImages(() => {
  drawPieces();
  // create backend game and sync initial state
  createGame();
});
