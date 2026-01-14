/***********************
 * GLOBAL GAME STATE
 ***********************/
let board = Array.from({ length: 8 }, () => Array(8).fill(null));
let currentTurn = 'w';
let gameOver = false;
let browsingHistory = false;
let checkKingPos = null;

let selectedPiece = null;
let selectedPos = null;
let possibleMoves = [];

let moveHistory = [];
let redoHistory = [];

/***********************
 * HELPERS
 ***********************/
function getPieceColor(piece) {
  if (!piece) return null;
  return piece.startsWith('w_') ? 'w' : 'b';
}

function serverPieceToClient(s) {
  return s ? s.toLowerCase() : null;
}

function findPiecePosition(key) {
  for (let r = 0; r < 8; r++) {
    for (let c = 0; c < 8; c++) {
      if (board[r][c] === key) return { row: r, col: c };
    }
  }
  return null;
}

function snapshotState() {
  return {
    board: board.map(r => r.slice()),
    turn: currentTurn,
    checkKingPos: checkKingPos ? { ...checkKingPos } : null,
    gameOver
  };
}

function restoreState(s) {
  for (let r = 0; r < 8; r++)
    for (let c = 0; c < 8; c++)
      board[r][c] = s.board[r][c];

  currentTurn = s.turn;
  checkKingPos = s.checkKingPos;
  gameOver = s.gameOver;
  selectedPiece = null;
  selectedPos = null;
  possibleMoves = [];
}

/***********************
 * CANVAS SETUP
 ***********************/
const canvas = document.getElementById('chessBoard');
const ctx = canvas.getContext('2d');
const tileSize = 60;

/***********************
 * PIECE IMAGES
 ***********************/
const pieceTypes = [
  'w_pawn','w_rook','w_knight','w_bishop','w_queen','w_king',
  'b_pawn','b_rook','b_knight','b_bishop','b_queen','b_king'
];

const pieceImages = {};
let imagesLoaded = 0;

function preloadImages(cb) {
  pieceTypes.forEach(t => {
    const img = new Image();
    img.src = `assets/pieces/${t}.png`;
    img.onload = img.onerror = () => {
      if (++imagesLoaded === pieceTypes.length) cb();
    };
    pieceImages[t] = img;
  });
}

/***********************
 * BACKEND API
 ***********************/
const API_BASE = 'http://localhost:8081/api/game';
let gameId = null;
// WebSocket client
let stompClient = null;
let stompConnected = false;
let lastInCheck = false;

function connectWebSocket(id) {
  try {
  const socket = new SockJS('http://localhost:8081/ws');
    stompClient = Stomp.over(socket);
    stompClient.debug = function(){}; // silence debug
    stompClient.connect({}, function() {
      stompConnected = true;
      stompClient.subscribe('/topic/game.' + id, function(message) {
        try {
          const json = JSON.parse(message.body);
          // update board from remote update but do not add to local history
          for (let r = 0; r < 8; r++)
            for (let c = 0; c < 8; c++)
              board[r][c] = serverPieceToClient(json.board[r][c]);
          currentTurn = json.turn.toLowerCase().startsWith('w') ? 'w' : 'b';
          // set check highlight
          if (json.checkmate) {
            gameOver = true; checkKingPos = null;
            showGameOverMessage(`${json.winner === 'WHITE' ? 'White' : 'Black'} wins by checkmate`);
            playSound('mate');
          } else if (json.inCheck) {
            const kingKey = (json.turn && json.turn.toLowerCase().startsWith('w')) ? 'w_king' : 'b_king';
            checkKingPos = findPiecePosition(kingKey);
            if (!lastInCheck) playSound('check');
          } else {
            checkKingPos = null;
          }
          lastInCheck = !!json.inCheck;
          renderMoveList(json.moves || []);
          // animate remote last move if available (detect capture)
          const moves = json.moves || [];
          if (moves.length > 0) {
            const last = moves[moves.length-1];
            const capture = !!board[last.toY][last.toX] && board[last.toY][last.toX] !== board[last.fromY][last.fromX];
            animateRemoteMove(last.fromY, last.fromX, last.toY, last.toX);
            if (capture) playSound('capture'); else playSound('move');
          } else {
            drawBoard(); drawPieces();
          }
        } catch (e) { console.error('WS message handling error', e); }
      });
    });
  } catch (e) { console.error('WebSocket connect error', e); }
}

async function createGame() {
  const res = await fetch(`${API_BASE}/new`, { method: 'POST' });
  gameId = await res.text();
  browsingHistory = false;
  gameOver = false;
  if (stompClient) { try { stompClient.disconnect(); } catch(e){} }
  connectWebSocket(gameId);
  updateGameIdDisplay(gameId);
  await fetchState();
}

async function fetchState() {
  const res = await fetch(`${API_BASE}/${gameId}/state`);
  const json = await res.json();

  // ensure websocket connected for this game (useful when loading existing game)
  if (gameId && !stompConnected) {
    if (stompClient) { try { stompClient.disconnect(); } catch(e){} }
    connectWebSocket(gameId);
  }

  for (let r = 0; r < 8; r++)
    for (let c = 0; c < 8; c++)
      board[r][c] = serverPieceToClient(json.board[r][c]);

  currentTurn = json.turn.toLowerCase().startsWith('w') ? 'w' : 'b';
  renderMoveList(json.moves || []);

  if (json.checkmate) {
    gameOver = true;
    checkKingPos = null;
    showGameOverMessage(`${json.winner === 'WHITE' ? 'White' : 'Black'} wins by checkmate`);
    playSound('mate');
  } else if (json.inCheck) {
    const kingKey = currentTurn === 'w' ? 'w_king' : 'b_king';
    checkKingPos = findPiecePosition(kingKey);
    if (!lastInCheck) playSound('check');
  } else {
    checkKingPos = null;
  }
  lastInCheck = !!json.inCheck;

  drawBoard();
  drawPieces();
}

async function applyMoveToServer(fromRow, fromCol, toRow, toCol) {
  const res = await fetch(`${API_BASE}/${gameId}/move`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ fromX: fromCol, fromY: fromRow, toX: toCol, toY: toRow })
  });

  if (!res.ok) return false;

  const json = await res.json();
  moveHistory.push(snapshotState());
  redoHistory = [];
  // animate the move (if available) then update board
  const moves = json.moves || [];
  if (moves.length > 0) {
    const last = moves[moves.length-1];
    const pieceKey = board[last.fromY][last.fromX];
    const capture = !!board[last.toY][last.toX] && board[last.toY][last.toX] !== pieceKey;
    await animateMove(last.fromY, last.fromX, last.toY, last.toX, pieceKey);
    if (capture) playSound('capture'); else playSound('move');
  }

  for (let r = 0; r < 8; r++)
    for (let c = 0; c < 8; c++)
      board[r][c] = serverPieceToClient(json.board[r][c]);

  currentTurn = json.turn.toLowerCase().startsWith('w') ? 'w' : 'b';
  if (json.checkmate) { gameOver = true; checkKingPos = null; showGameOverMessage(`${json.winner === 'WHITE' ? 'White' : 'Black'} wins by checkmate`); }
  else if (json.inCheck) { const kingKey = currentTurn === 'w' ? 'w_king' : 'b_king'; checkKingPos = findPiecePosition(kingKey); }
  else checkKingPos = null;

  possibleMoves = [];
  drawBoard(); drawPieces();
  // move sound is played above conditionally (capture vs move)
  return true;
}

/**
 * Simple animation of moving piece from one square to another on the client side.
 * Returns a promise that resolves when animation finishes.
 */
function animateMove(fromRow, fromCol, toRow, toCol, pieceKey) {
  return new Promise(resolve => {
    const duration = 220; // ms
    const start = performance.now();
    const img = pieceImages[pieceKey];
    // temporarly remove piece from board for drawing base
    const original = board[fromRow][fromCol];
    board[fromRow][fromCol] = null;

    function frame(now) {
      const t = Math.min(1, (now - start) / duration);
      drawBoard(); drawPieces();
      const sx = fromCol * tileSize + (toCol - fromCol) * tileSize * t;
      const sy = fromRow * tileSize + (toRow - fromRow) * tileSize * t;
      if (img) ctx.drawImage(img, sx, sy, tileSize, tileSize);
      if (t < 1) requestAnimationFrame(frame); else {
        board[fromRow][fromCol] = original;
        resolve();
      }
    }
    requestAnimationFrame(frame);
  });
}

function animateRemoteMove(fromRow, fromCol, toRow, toCol) {
  const pieceKey = board[fromRow][fromCol];
  // perform animation and then set board state by fetching state (server already pushed)
  animateMove(fromRow, fromCol, toRow, toCol, pieceKey).then(() => fetchState());
}

// Sounds (optional) - try asset files, otherwise fall back to a tiny WebAudio synth
let audioCtx = null;
function ensureAudioCtx() { if (!audioCtx) audioCtx = new (window.AudioContext || window.webkitAudioContext)(); }
function synthBeep(type) {
  ensureAudioCtx();
  const now = audioCtx.currentTime;
  const o = audioCtx.createOscillator();
  const g = audioCtx.createGain();
  let freq = 800, dur = 0.08;
  if (type === 'capture') { freq = 600; dur = 0.12; }
  if (type === 'check') { freq = 1000; dur = 0.12; }
  if (type === 'mate') { freq = 300; dur = 0.35; }
  o.type = 'sine';
  o.frequency.setValueAtTime(freq, now);
  g.gain.setValueAtTime(0.0001, now);
  g.gain.exponentialRampToValueAtTime(0.2, now + 0.01);
  g.gain.exponentialRampToValueAtTime(0.0001, now + dur);
  o.connect(g); g.connect(audioCtx.destination);
  o.start(now); o.stop(now + dur + 0.02);
}

const sounds = {};
async function loadSounds() {
  const names = ['move','capture','check','mate'];
  for (const n of names) {
    const url = `assets/sounds/${n}.mp3`;
    try {
      const r = await fetch(url, { method: 'GET' });
      if (r.ok) {
        sounds[n] = new Audio(url);
        continue;
      }
    } catch (e) {
      // fall through to synth
    }
    // fallback to synth function wrapper
    sounds[n] = { play: () => { try { synthBeep(n); } catch(e){} } };
  }
}

function playSound(name) {
  try {
    const s = sounds[name];
    if (!s) return;
    if (typeof s.play === 'function') s.play();
  } catch (e) {}
}

/***********************
 * UI
 ***********************/
function renderMoveList(moves) {
  const ol = document.getElementById('moveList');
  ol.innerHTML = '';
  for (let i = 0; i < moves.length; i += 2) {
    const li = document.createElement('li');
    li.textContent = `${i/2+1}. ${moves[i]?.san || ''} ${moves[i+1]?.san || ''}`;
    ol.appendChild(li);
  }
}

// Game ID UI helpers
function updateGameIdDisplay(id) {
  const linkInput = document.getElementById('gameLinkInput');
  const copyBtn = document.getElementById('copyLinkBtn');
  const openBtn = document.getElementById('openLinkBtn');
  if (!linkInput) return;
  if (id) {
    const url = `${location.origin}${location.pathname}?game=${id}`;
    linkInput.value = url;
    if (copyBtn) copyBtn.disabled = false;
    if (openBtn) openBtn.disabled = false;
  } else {
    linkInput.value = '';
    if (copyBtn) copyBtn.disabled = true;
    if (openBtn) openBtn.disabled = true;
  }
}

function copyGameLink() {
  const linkInput = document.getElementById('gameLinkInput');
  if (!linkInput || !linkInput.value) return showToast('No game to copy');
  const link = linkInput.value;
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard.writeText(link).then(() => showToast('Link copied'))
      .catch(() => { prompt('Copy this link', link); });
  } else {
    prompt('Copy this link', link);
  }
}

function joinGameById() {
  const input = document.getElementById('joinInput');
  if (!input) return;
  const val = input.value.trim();
  if (!val) return showToast('Enter a game id');
  // validate the id by calling the state endpoint
  fetch(`${API_BASE}/${val}/state`).then(res => {
    if (!res.ok) return res.text().then(t => { throw new Error(t || res.status); });
    return res.json();
  }).then(json => {
    gameId = val;
    if (stompClient) { try { stompClient.disconnect(); } catch(e){} }
    connectWebSocket(gameId);
    updateGameIdDisplay(gameId);
    // populate board with returned state
    for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) board[r][c] = serverPieceToClient(json.board[r][c]);
    currentTurn = json.turn.toLowerCase().startsWith('w') ? 'w' : 'b';
    renderMoveList(json.moves || []);
    drawBoard(); drawPieces();
    showToast('Joined game ' + gameId);
  }).catch(err => {
    console.error('Join failed', err);
    showToast('Failed to join: ' + (err.message || err));
  });
}

function openGameLink() {
  const linkInput = document.getElementById('gameLinkInput');
  if (!linkInput || !linkInput.value) return showToast('No game to open');
  window.open(linkInput.value, '_blank');
}

// small transient toast
function showToast(msg) {
  let t = document.getElementById('miniToast');
  if (!t) {
    t = document.createElement('div');
    t.id = 'miniToast';
    t.style.position = 'fixed';
    t.style.bottom = '20px';
    t.style.right = '20px';
    t.style.background = 'rgba(0,0,0,0.8)';
    t.style.color = '#fff';
    t.style.padding = '8px 12px';
    t.style.borderRadius = '6px';
    t.style.zIndex = 9999;
    document.body.appendChild(t);
  }
  t.textContent = msg;
  t.style.opacity = '1';
  clearTimeout(t._timeout);
  t._timeout = setTimeout(() => { t.style.transition = 'opacity 300ms'; t.style.opacity = '0'; }, 1800);
}

function showGameOverMessage(msg) {
  alert(msg);
}

/***********************
 * DRAWING
 ***********************/
function drawBoard() {
  for (let r = 0; r < 8; r++) {
    for (let c = 0; c < 8; c++) {
      ctx.fillStyle = (r + c) % 2 ? '#b58863' : '#f0d9b5';
      ctx.fillRect(c * tileSize, r * tileSize, tileSize, tileSize);

      if (possibleMoves.some(m => m.toY === r && m.toX === c)) {
        ctx.fillStyle = 'rgba(0,200,0,0.3)';
        ctx.beginPath();
        ctx.arc(c*tileSize+30, r*tileSize+30, 10, 0, Math.PI*2);
        ctx.fill();
      }
    }
  }
}

function drawPieces() {
  for (let r = 0; r < 8; r++)
    for (let c = 0; c < 8; c++)
      if (board[r][c])
        ctx.drawImage(pieceImages[board[r][c]], c*tileSize, r*tileSize, tileSize, tileSize);

  if (checkKingPos) {
    ctx.fillStyle = 'rgba(255,0,0,0.4)';
    ctx.fillRect(checkKingPos.col*tileSize, checkKingPos.row*tileSize, tileSize, tileSize);
  }
}

/***********************
 * INPUT HANDLING
 ***********************/
canvas.addEventListener('click', async e => {
  if (gameOver || browsingHistory) return;

  const col = Math.floor(e.offsetX / tileSize);
  const row = Math.floor(e.offsetY / tileSize);
  const piece = board[row][col];

  if (selectedPiece) {
    if (possibleMoves.some(m => m.toY === row && m.toX === col)) {
      await applyMoveToServer(selectedPos.row, selectedPos.col, row, col);
    }
    selectedPiece = null;
    selectedPos = null;
    possibleMoves = [];
    drawBoard(); drawPieces();
    return;
  }

  if (piece && getPieceColor(piece) === currentTurn) {
    selectedPiece = piece;
    selectedPos = { row, col };
    const res = await fetch(`${API_BASE}/${gameId}/legal`, {
      method: 'POST',
      headers: { 'Content-Type':'application/json' },
      body: JSON.stringify({ fromX: col, fromY: row })
    });
    possibleMoves = res.ok ? await res.json() : [];
    drawBoard(); drawPieces();
  }
});

/***********************
 * HISTORY BUTTONS
 ***********************/
document.getElementById('prevMoveBtn').onclick = () => {
  if (!moveHistory.length) return;
  redoHistory.push(snapshotState());
  restoreState(moveHistory.pop());
  browsingHistory = true;
  drawBoard(); drawPieces();
};

document.getElementById('nextMoveBtn').onclick = () => {
  if (!redoHistory.length) return;
  moveHistory.push(snapshotState());
  restoreState(redoHistory.pop());
  drawBoard(); drawPieces();
};

// Reset button: ask backend to reset the game to initial position
const resetBtn = document.getElementById('resetBtn');
if (resetBtn) {
  resetBtn.onclick = async () => {
    if (!gameId) return alert('No game');
    try {
      const res = await fetch(`${API_BASE}/${gameId}/reset`, { method: 'POST' });
      if (!res.ok) {
        const txt = await res.text().catch(() => '');
        console.error('Reset failed', res.status, txt);
        return alert('Reset failed: ' + res.status + ' ' + txt);
      }
      // clear client state related to history/highlights
      gameOver = false;
      checkKingPos = null;
      browsingHistory = false;
      moveHistory = [];
      redoHistory = [];
      await fetchState();
    } catch (e) {
      console.error('Reset error', e);
      alert('Reset failed: ' + e.message);
    }
  };
}

/***********************
 * INIT
 ***********************/
drawBoard();
preloadImages(() => {
  drawPieces();
  // load optional sounds, then either create a new game or join one from URL
  loadSounds().then(() => {
    // if a game id is present in the URL (e.g. ?game=ID), join it; otherwise create new
    const params = new URLSearchParams(window.location.search);
    const gid = params.get('game');
    if (gid) {
      gameId = gid;
      connectWebSocket(gameId);
      updateGameIdDisplay(gameId);
      fetchState();
    } else {
      createGame();
    }
  });
});

// wire up game id UI buttons
const copyBtn = document.getElementById('copyLinkBtn');
if (copyBtn) copyBtn.onclick = copyGameLink;
const openBtn = document.getElementById('openLinkBtn');
if (openBtn) openBtn.onclick = openGameLink;
const joinBtn = document.getElementById('joinBtn');
if (joinBtn) joinBtn.onclick = joinGameById;
const joinInput = document.getElementById('joinInput');
if (joinInput) joinInput.addEventListener('keydown', e => { if (e.key === 'Enter') joinGameById(); });
