package com.example.server

/**
 * Generates the self-contained, mobile-responsive HTML5/CSS/JS Koridor browser client
 * served directly by [LocalKoridorServer] over Wi-Fi / Hotspot.
 *
 * Friends require ZERO app install and ZERO account creation — only their display name!
 */
object WebClientHtmlBuilder {

    fun buildHtml(roomCode: String): String = """<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<title>Koridor — Canlı Masa ($roomCode)</title>
<style>
  :root {
    --bg1: #24160e; --bg2: #150c07; --card: #2e1d13; --border: #5a3b26;
    --text: #faf1e4; --muted: #cbb49a; --accent: #e5a447; --onAccent: #24150a;
    --frame: #3e2414; --groove: #2a170c; --tLight: #eed8b5; --tDark: #dfc194;
    --p1: #f8f0e3; --p1Rim: #bba78b; --p2: #c84b31; --p2Rim: #7d2312;
    --wall: #d9943b; --wallHi: #ffca7a; --valid: #2d9c6a; --last: #f6b94e; --err: #e84855;
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  body {
    margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: linear-gradient(160deg, var(--bg1), var(--bg2));
    color: var(--text); min-height: 100dvh; display: flex; justify-content: center;
    padding: 12px;
  }
  .app { width: 100%; max-width: 980px; display: flex; flex-direction: column; gap: 12px; }
  .topbar {
    display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px;
    background: var(--card); border: 1px solid var(--border); border-radius: 16px; padding: 10px 14px;
  }
  .brand { font-weight: 800; font-size: 18px; letter-spacing: 0.3px; display: flex; align-items: center; gap: 8px; }
  .badge {
    font-size: 12px; font-weight: 700; padding: 4px 10px; border-radius: 999px;
    background: rgba(255,255,255,0.08); border: 1px solid var(--border); color: var(--text);
    display: inline-flex; align-items: center; gap: 5px;
  }
  .badge.accent { background: var(--accent); color: var(--onAccent); border-color: transparent; }
  .badge.live { background: #1e7e56; color: #fff; border-color: transparent; }
  .layout { display: flex; flex-direction: column; gap: 12px; }
  @media (min-width: 780px) {
    .layout { flex-direction: row; align-items: flex-start; }
    .board-col { flex: 1.15; }
    .side-col { flex: 0.85; position: sticky; top: 12px; }
  }
  .card {
    background: var(--card); border: 1px solid var(--border); border-radius: 18px; padding: 14px;
    box-shadow: 0 10px 28px rgba(0,0,0,0.28);
  }
  .join-card { max-width: 440px; margin: 28px auto; text-align: center; }
  .join-card h1 { margin: 4px 0 8px; font-size: 26px; }
  .join-card p { margin: 0 0 18px; color: var(--muted); font-size: 14px; line-height: 1.5; }
  input[type=text] {
    width: 100%; padding: 14px 16px; border-radius: 14px; border: 1.5px solid var(--border);
    background: rgba(0,0,0,0.2); color: var(--text); font-size: 16px; outline: none; margin-bottom: 12px;
  }
  input[type=text]:focus { border-color: var(--accent); }
  button {
    font: inherit; font-weight: 700; border: none; border-radius: 14px; cursor: pointer;
    min-height: 48px; padding: 10px 16px; transition: transform .1s ease, opacity .15s ease;
  }
  button:active { transform: scale(0.97); }
  button:disabled { opacity: 0.45; cursor: not-allowed; }
  .btn-primary { background: var(--accent); color: var(--onAccent); width: 100%; font-size: 16px; }
  .btn-secondary { background: rgba(255,255,255,0.09); color: var(--text); border: 1px solid var(--border); }
  .btn-danger { background: rgba(232,72,85,0.18); color: #ff8a93; border: 1px solid rgba(232,72,85,0.45); }
  .hud-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
  .player-pill {
    display: flex; align-items: center; justify-content: space-between; gap: 10px;
    padding: 10px 12px; border-radius: 14px; background: rgba(0,0,0,0.18);
    border: 1.5px solid transparent; transition: border-color .2s;
  }
  .player-pill.active { border-color: var(--accent); box-shadow: 0 0 0 2px rgba(229,164,71,0.22); }
  .pawn-dot { width: 22px; height: 22px; border-radius: 50%; flex-shrink: 0; border: 2px solid rgba(255,255,255,0.45); }
  .clock {
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-weight: 800; font-size: 18px;
    padding: 4px 10px; border-radius: 10px; background: rgba(0,0,0,0.28);
  }
  .clock.low { color: #ff6b78; animation: pulse 1s infinite; }
  @keyframes pulse { 0%,100%{opacity:1} 50%{opacity:.55} }
  .walls-bar { display: flex; gap: 3px; margin-top: 4px; }
  .wall-pip { width: 10px; height: 5px; border-radius: 2px; background: var(--wall); opacity: .25; }
  .wall-pip.on { opacity: 1; }
  .board-wrap {
    position: relative; width: 100%; max-width: 560px; margin: 0 auto; aspect-ratio: 1 / 1;
    border-radius: 20px; overflow: hidden; background: var(--frame);
    box-shadow: 0 14px 36px rgba(0,0,0,0.42); touch-action: manipulation;
  }
  canvas { width: 100%; height: 100%; display: block; }
  .controls-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 10px; }
  .ctrl-btn {
    min-height: 48px; padding: 8px; border-radius: 12px; font-size: 13px;
    background: rgba(255,255,255,0.08); color: var(--text); border: 1.5px solid var(--border);
  }
  .ctrl-btn.selected { background: var(--accent); color: var(--onAccent); border-color: var(--accent); }
  .confirm-bar {
    display: flex; gap: 8px; margin-top: 8px;
  }
  .emoji-bar { display: flex; gap: 6px; justify-content: space-between; margin-top: 10px; }
  .emoji-btn {
    flex: 1; min-height: 44px; padding: 6px 0; font-size: 20px; border-radius: 12px;
    background: rgba(255,255,255,0.07); border: 1px solid var(--border);
  }
  .float-layer {
    position: absolute; inset: 0; pointer-events: none; overflow: hidden;
  }
  .float-emoji {
    position: absolute; bottom: 16px; left: 50%; transform: translateX(-50%);
    background: rgba(0,0,0,0.72); color: #fff; padding: 6px 14px; border-radius: 999px;
    font-size: 16px; font-weight: 700; display: flex; align-items: center; gap: 6px;
    animation: floatUp 2.4s ease-out forwards; white-space: nowrap;
  }
  @keyframes floatUp {
    0% { opacity: 0; transform: translate(-50%, 10px) scale(0.8); }
    15% { opacity: 1; transform: translate(-50%, -12px) scale(1.05); }
    80% { opacity: 1; transform: translate(-50%, -88px) scale(1); }
    100% { opacity: 0; transform: translate(-50%, -125px) scale(0.95); }
  }
  .banner {
    padding: 10px 12px; border-radius: 12px; font-size: 13px; font-weight: 600;
    background: rgba(232,72,85,0.18); border: 1px solid rgba(232,72,85,0.5); color: #ffb3b9;
    margin-top: 8px; display: none;
  }
  .lobby-seats { display: flex; flex-direction: column; gap: 10px; margin: 12px 0; }
  .seat {
    display: flex; align-items: center; justify-content: space-between;
    padding: 12px 14px; border-radius: 14px; background: rgba(0,0,0,0.2); border: 1px solid var(--border);
  }
  .ready-tag { padding: 4px 10px; border-radius: 999px; font-size: 12px; font-weight: 700; }
  .ready-yes { background: #1e7e56; color: #fff; }
  .ready-no { background: rgba(255,255,255,0.1); color: var(--muted); }
  .win-box {
    text-align: center; padding: 14px; border-radius: 16px;
    background: rgba(229,164,71,0.14); border: 1.5px solid var(--accent); margin-bottom: 10px;
  }
  .hidden { display: none !important; }
</style>
</head>
<body>
<div class="app">
  <div class="topbar">
    <div class="brand">♟️ Koridor <span class="badge">Oda: <span id="roomCodeTxt">$roomCode</span></span></div>
    <div style="display:flex; gap:6px; align-items:center;">
      <span class="badge" id="roleBadge">Bağlanıyor...</span>
      <span class="badge live" id="specBadge">👁 0</span>
    </div>
  </div>

  <!-- Join Card -->
  <div id="joinView" class="card join-card">
    <h1 id="joinTitle">Koridor Masasına Katıl</h1>
    <p id="joinSub">Hesap açmana gerek yok — sadece oyunda görünecek adını yaz ve başla.</p>
    <input type="text" id="nameInput" maxlength="24" placeholder="Oyundaki adın (örn. Ahmet)" autocomplete="nickname" />
    <button class="btn-primary" id="joinBtn">Oyuna Katıl</button>
    <div id="joinError" class="banner"></div>
  </div>

  <!-- Lobby View -->
  <div id="lobbyView" class="card hidden" style="max-width:520px;margin:12px auto;width:100%;">
    <h2 style="margin:0 0 6px;">Bekleme Odası</h2>
    <p style="margin:0 0 12px;color:var(--muted);font-size:14px;" id="lobbyHint">İki oyuncu da Hazır verdiğinde maç otomatik başlayacak.</p>
    <div class="lobby-seats">
      <div class="seat">
        <div><strong id="lobbyHostName">Ev Sahibi</strong> <span style="font-size:12px;color:var(--muted);">(1. Oyuncu)</span></div>
        <span class="ready-tag ready-no" id="lobbyHostReady">Bekliyor</span>
      </div>
      <div class="seat">
        <div><strong id="lobbyGuestName">Rakip bekleniyor...</strong> <span style="font-size:12px;color:var(--muted);">(2. Oyuncu)</span></div>
        <span class="ready-tag ready-no" id="lobbyGuestReady">Bekliyor</span>
      </div>
    </div>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;font-size:13px;color:var(--muted);">
      <span>⏱ Süre: <strong id="lobbyTimeTxt" style="color:var(--text);">2 Dakika</strong></span>
      <span>🎨 Tema: <strong id="lobbyThemeTxt" style="color:var(--text);">Klasik Ahşap</strong></span>
    </div>
    <button class="btn-primary" id="readyBtn">Hazırım!</button>
  </div>

  <!-- Game / Spectator View -->
  <div id="gameView" class="layout hidden">
    <div class="board-col">
      <div class="board-wrap" id="boardWrap">
        <canvas id="boardCanvas" width="720" height="720"></canvas>
        <div class="float-layer" id="floatLayer"></div>
      </div>
      <div id="gameError" class="banner"></div>
    </div>

    <div class="side-col">
      <div class="card">
        <div id="winBox" class="win-box hidden">
          <div style="font-size:20px;font-weight:800;" id="winTitle">Kazanan!</div>
          <div style="font-size:13px;color:var(--muted);margin:4px 0 12px;" id="winReasonTxt"></div>
          <button class="btn-primary" id="rematchBtn">🔄 Tekrar Oyna (Rövanş)</button>
          <div id="rematchStatus" style="font-size:12px;color:var(--muted);margin-top:6px;"></div>
        </div>

        <div style="display:flex;flex-direction:column;gap:8px;">
          <div class="player-pill" id="topPlayerCard">
            <div style="display:flex;align-items:center;gap:10px;">
              <div class="pawn-dot" id="topPawnDot"></div>
              <div>
                <div style="font-weight:700;font-size:14px;" id="topPlayerName">Oyuncu</div>
                <div class="walls-bar" id="topWallsBar"></div>
              </div>
            </div>
            <div class="clock" id="topClock">02:00</div>
          </div>

          <div class="player-pill" id="botPlayerCard">
            <div style="display:flex;align-items:center;gap:10px;">
              <div class="pawn-dot" id="botPawnDot"></div>
              <div>
                <div style="font-weight:700;font-size:14px;" id="botPlayerName">Oyuncu</div>
                <div class="walls-bar" id="botWallsBar"></div>
              </div>
            </div>
            <div class="clock" id="botClock">02:00</div>
          </div>
        </div>

        <div id="turnBanner" style="text-align:center;margin-top:10px;font-size:14px;font-weight:700;color:var(--accent);"></div>

        <div id="playerControls" class="hidden">
          <div class="controls-grid">
            <button class="ctrl-btn selected" id="modePawnBtn">♟️ Piyon</button>
            <button class="ctrl-btn" id="modeWallHBtn">➖ Yatay</button>
            <button class="ctrl-btn" id="modeWallVBtn">❙ Dikey</button>
          </div>
          <div id="confirmWallBar" class="confirm-bar hidden">
            <button class="btn-primary" id="confirmWallBtn" style="flex:1;">Engeli Yerleştir</button>
            <button class="btn-secondary" id="cancelWallBtn">İptal</button>
          </div>
          <div style="margin-top:10px;">
            <button class="btn-danger" id="resignBtn" style="width:100%;min-height:42px;font-size:13px;">Oyundan Çekil</button>
          </div>
        </div>

        <div style="margin-top:12px;">
          <div style="font-size:12px;color:var(--muted);margin-bottom:4px;">Hızlı Tepki Gönder (Oyuncular & İzleyiciler)</div>
          <div class="emoji-bar" id="emojiBar">
            <button class="emoji-btn" data-emoji="🔥">🔥</button>
            <button class="emoji-btn" data-emoji="👏">👏</button>
            <button class="emoji-btn" data-emoji="😮">😮</button>
            <button class="emoji-btn" data-emoji="🤔">🤔</button>
            <button class="emoji-btn" data-emoji="😂">😂</button>
            <button class="emoji-btn" data-emoji="🏆">🏆</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</div>

<script>
(function() {
  const ROOM_CODE = "$roomCode";
  const THEMES = {
    CLASSIC_WOOD: {
      name: "Klasik Ahşap", bg1: "#24160e", bg2: "#150c07", card: "#2e1d13", border: "#5a3b26",
      text: "#faf1e4", muted: "#cbb49a", accent: "#e5a447", onAccent: "#24150a",
      frame: "#3e2414", groove: "#2a170c", tLight: "#eed8b5", tDark: "#dfc194",
      p1: "#f8f0e3", p1Hi: "#ffffff", p1Rim: "#bba78b",
      p2: "#c84b31", p2Hi: "#ff8869", p2Rim: "#7d2312",
      wall: "#d9943b", wallHi: "#ffca7a", valid: "#2d9c6a", last: "#f6b94e", err: "#e84855"
    },
    MARBLE_NIGHT: {
      name: "Mermer Gece", bg1: "#0e1320", bg2: "#070a12", card: "#161d2f", border: "#2f3d5e",
      text: "#f2f5fc", muted: "#9aa8c7", accent: "#e8c167", onAccent: "#121622",
      frame: "#101625", groove: "#0b101c", tLight: "#27334d", tDark: "#1e283e",
      p1: "#ebc56a", p1Hi: "#ffebb0", p1Rim: "#9a782a",
      p2: "#45d0e6", p2Hi: "#b5f5ff", p2Rim: "#187c8f",
      wall: "#d4ac54", wallHi: "#ffe6a3", valid: "#56e39f", last: "#63d9f7", err: "#ff5a6e"
    },
    MINIMAL_NORDIC: {
      name: "Minimal İskandinav", bg1: "#f6f3ec", bg2: "#ebe5d9", card: "#ffffff", border: "#ddd5c7",
      text: "#1f2421", muted: "#636b66", accent: "#d4653e", onAccent: "#ffffff",
      frame: "#dcd4c6", groove: "#cfc6b6", tLight: "#ffffff", tDark: "#f2ece2",
      p1: "#d4653e", p1Hi: "#f29a79", p1Rim: "#8c391c",
      p2: "#2b6a68", p2Hi: "#64ada9", p2Rim: "#184241",
      wall: "#39403c", wallHi: "#67726c", valid: "#2e9e72", last: "#d4653e", err: "#d93b4b"
    }
  };

  let clientId = localStorage.getItem("koridor_cid") || ("web_" + Math.random().toString(36).slice(2, 10));
  localStorage.setItem("koridor_cid", clientId);
  let myName = localStorage.getItem("koridor_name") || "";
  let myRole = "NONE"; // GUEST or SPECTATOR
  let state = null;
  let mode = "PAWN"; // PAWN, H, V
  let pendingWall = null;
  let lastSeenReactionId = 0;
  let serverOffsetMs = 0;

  const els = {
    joinView: document.getElementById("joinView"),
    lobbyView: document.getElementById("lobbyView"),
    gameView: document.getElementById("gameView"),
    nameInput: document.getElementById("nameInput"),
    joinBtn: document.getElementById("joinBtn"),
    joinTitle: document.getElementById("joinTitle"),
    joinSub: document.getElementById("joinSub"),
    joinError: document.getElementById("joinError"),
    roleBadge: document.getElementById("roleBadge"),
    specBadge: document.getElementById("specBadge"),
    lobbyHostName: document.getElementById("lobbyHostName"),
    lobbyGuestName: document.getElementById("lobbyGuestName"),
    lobbyHostReady: document.getElementById("lobbyHostReady"),
    lobbyGuestReady: document.getElementById("lobbyGuestReady"),
    lobbyTimeTxt: document.getElementById("lobbyTimeTxt"),
    lobbyThemeTxt: document.getElementById("lobbyThemeTxt"),
    readyBtn: document.getElementById("readyBtn"),
    canvas: document.getElementById("boardCanvas"),
    floatLayer: document.getElementById("floatLayer"),
    gameError: document.getElementById("gameError"),
    winBox: document.getElementById("winBox"),
    winTitle: document.getElementById("winTitle"),
    winReasonTxt: document.getElementById("winReasonTxt"),
    rematchBtn: document.getElementById("rematchBtn"),
    rematchStatus: document.getElementById("rematchStatus"),
    topPlayerCard: document.getElementById("topPlayerCard"),
    botPlayerCard: document.getElementById("botPlayerCard"),
    topPawnDot: document.getElementById("topPawnDot"),
    botPawnDot: document.getElementById("botPawnDot"),
    topPlayerName: document.getElementById("topPlayerName"),
    botPlayerName: document.getElementById("botPlayerName"),
    topWallsBar: document.getElementById("topWallsBar"),
    botWallsBar: document.getElementById("botWallsBar"),
    topClock: document.getElementById("topClock"),
    botClock: document.getElementById("botClock"),
    turnBanner: document.getElementById("turnBanner"),
    playerControls: document.getElementById("playerControls"),
    modePawnBtn: document.getElementById("modePawnBtn"),
    modeWallHBtn: document.getElementById("modeWallHBtn"),
    modeWallVBtn: document.getElementById("modeWallVBtn"),
    confirmWallBar: document.getElementById("confirmWallBar"),
    confirmWallBtn: document.getElementById("confirmWallBtn"),
    cancelWallBtn: document.getElementById("cancelWallBtn"),
    resignBtn: document.getElementById("resignBtn")
  };

  if (myName) els.nameInput.value = myName;

  function applyTheme(themeKey) {
    const t = THEMES[themeKey] || THEMES.CLASSIC_WOOD;
    const r = document.documentElement.style;
    Object.keys(t).forEach(k => { if (k !== "name") r.setProperty("--" + k, t[k]); });
  }

  function showBanner(el, msg) {
    if (!msg) { el.style.display = "none"; return; }
    el.textContent = msg;
    el.style.display = "block";
    clearTimeout(el._t);
    el._t = setTimeout(() => { el.style.display = "none"; }, 3200);
  }

  function formatTime(ms, tcSec) {
    if (tcSec === 0) return "∞";
    const s = Math.max(0, Math.ceil(ms / 1000));
    const m = Math.floor(s / 60);
    const rem = s % 60;
    return String(m).padStart(2, "0") + ":" + String(rem).padStart(2, "0");
  }

  function isFlipped() { return myRole === "GUEST"; }

  function parseWalls(arr) {
    return (arr || []).map(s => {
      const p = s.split(":");
      return { o: p[0], r: parseInt(p[1], 10), c: parseInt(p[2], 10) };
    });
  }

  function isStepBlocked(r1, c1, r2, c2, walls) {
    if (r2 < 0 || r2 > 8 || c2 < 0 || c2 > 8) return true;
    const dr = r2 - r1, dc = c2 - c1;
    if (Math.abs(dr) + Math.abs(dc) !== 1) return true;
    if (dr === -1) return walls.some(w => w.o === "H" && w.r === r1 - 1 && (w.c === c1 || w.c === c1 - 1));
    if (dr === 1) return walls.some(w => w.o === "H" && w.r === r1 && (w.c === c1 || w.c === c1 - 1));
    if (dc === -1) return walls.some(w => w.o === "V" && w.c === c1 - 1 && (w.r === r1 || w.r === r1 - 1));
    return walls.some(w => w.o === "V" && w.c === c1 && (w.r === r1 || w.r === r1 - 1));
  }

  function getValidPawnMoves(st, player) {
    const walls = parseWalls(st.walls);
    const my = player === 1 ? { r: st.p1Row, c: st.p1Col } : { r: st.p2Row, c: st.p2Col };
    const op = player === 1 ? { r: st.p2Row, c: st.p2Col } : { r: st.p1Row, c: st.p1Col };
    const out = [];
    [[-1,0],[1,0],[0,-1],[0,1]].forEach(([dr, dc]) => {
      const nr = my.r + dr, nc = my.c + dc;
      if (isStepBlocked(my.r, my.c, nr, nc, walls)) return;
      if (nr === op.r && nc === op.c) {
        const jr = nr + dr, jc = nc + dc;
        if (!isStepBlocked(nr, nc, jr, jc, walls)) out.push({ r: jr, c: jc });
        else {
          const sides = dr !== 0 ? [[0,-1],[0,1]] : [[-1,0],[1,0]];
          sides.forEach(([sdr, sdc]) => {
            if (!isStepBlocked(nr, nc, nr + sdr, nc + sdc, walls)) out.push({ r: nr + sdr, c: nc + sdc });
          });
        }
      } else out.push({ r: nr, c: nc });
    });
    return out;
  }

  function hasPath(startR, startC, goalRow, walls) {
    if (startR === goalRow) return true;
    const vis = Array.from({ length: 9 }, () => Array(9).fill(false));
    const q = [[startR, startC]];
    vis[startR][startC] = true;
    while (q.length) {
      const [r, c] = q.shift();
      for (const [dr, dc] of [[-1,0],[1,0],[0,-1],[0,1]]) {
        const nr = r + dr, nc = c + dc;
        if (nr >= 0 && nr < 9 && nc >= 0 && nc < 9 && !vis[nr][nc] && !isStepBlocked(r, c, nr, nc, walls)) {
          if (nr === goalRow) return true;
          vis[nr][nc] = true;
          q.push([nr, nc]);
        }
      }
    }
    return false;
  }

  function validateWallClient(st, wall) {
    if (st.p2WallsLeft <= 0) return { ok: false, msg: "Kalan engelin kalmadı!" };
    const walls = parseWalls(st.walls);
    for (const w of walls) {
      if (w.r === wall.r && w.c === wall.c) return { ok: false, msg: "Bu konumda zaten engel var." };
      if (w.o === wall.o) {
        if (wall.o === "H" && w.r === wall.r && Math.abs(w.c - wall.c) === 1) return { ok: false, msg: "Engel çakışıyor." };
        if (wall.o === "V" && w.c === wall.c && Math.abs(w.r - wall.r) === 1) return { ok: false, msg: "Engel çakışıyor." };
      }
    }
    const test = walls.concat([wall]);
    if (!hasPath(st.p1Row, st.p1Col, 0, test) || !hasPath(st.p2Row, st.p2Col, 8, test)) {
      return { ok: false, msg: "Bu engel bir oyuncunun yolunu tamamen kapatıyor!" };
    }
    return { ok: true, msg: "" };
  }

  function spawnReaction(emoji, sender) {
    const div = document.createElement("div");
    div.className = "float-emoji";
    div.textContent = emoji + " " + (sender || "");
    div.style.left = (25 + Math.random() * 50) + "%";
    els.floatLayer.appendChild(div);
    setTimeout(() => div.remove(), 2500);
  }

  function renderWallsBar(container, count) {
    container.innerHTML = "";
    for (let i = 0; i < 10; i++) {
      const pip = document.createElement("div");
      pip.className = "wall-pip" + (i < count ? " on" : "");
      container.appendChild(pip);
    }
  }

  function drawBoard() {
    if (!state) return;
    const t = THEMES[state.theme] || THEMES.CLASSIC_WOOD;
    const canvas = els.canvas;
    const ctx = canvas.getContext("2d");
    const W = canvas.width;
    const pad = W * 0.045;
    const inner = W - pad * 2;
    const gap = inner * 0.022;
    const cell = (inner - gap * 8) / 9;
    const flip = isFlipped();

    const toScreenRow = r => flip ? (8 - r) : r;
    const toScreenCol = c => flip ? (8 - c) : c;
    const cellXY = (r, c) => [pad + toScreenCol(c) * (cell + gap), pad + toScreenRow(r) * (cell + gap)];

    ctx.clearRect(0, 0, W, W);
    ctx.fillStyle = t.frame;
    ctx.fillRect(0, 0, W, W);
    ctx.fillStyle = t.groove;
    ctx.beginPath();
    ctx.roundRect(pad - 6, pad - 6, inner + 12, inner + 12, 14);
    ctx.fill();

    // Parse last move highlight
    let lastPawnOrigin = null;
    let lastWallKey = "";
    if (state.lastMoveType === "PAWN" && state.lastMoveDetail.includes("->")) {
      const parts = state.lastMoveDetail.split(":")[1].split("->")[0].split(",");
      lastPawnOrigin = { r: parseInt(parts[0], 10), c: parseInt(parts[1], 10) };
    } else if (state.lastMoveType === "WALL") {
      lastWallKey = state.lastMoveDetail.slice(state.lastMoveDetail.indexOf(":") + 1);
    }

    // Draw 9x9 tiles
    for (let r = 0; r < 9; r++) {
      for (let c = 0; c < 9; c++) {
        const [x, y] = cellXY(r, c);
        ctx.fillStyle = (r + c) % 2 === 0 ? t.tLight : t.tDark;
        ctx.beginPath();
        ctx.roundRect(x, y, cell, cell, 7);
        ctx.fill();

        // Subtle goal row edge accent
        if (r === 0) {
          ctx.fillStyle = t.p1;
          ctx.globalAlpha = 0.22;
          ctx.fillRect(x + 6, flip ? y + cell - 4 : y + 1, cell - 12, 3);
          ctx.globalAlpha = 1;
        } else if (r === 8) {
          ctx.fillStyle = t.p2;
          ctx.globalAlpha = 0.22;
          ctx.fillRect(x + 6, flip ? y + 1 : y + cell - 4, cell - 12, 3);
          ctx.globalAlpha = 1;
        }

        if (lastPawnOrigin && lastPawnOrigin.r === r && lastPawnOrigin.c === c) {
          ctx.strokeStyle = t.last;
          ctx.lineWidth = 4;
          ctx.beginPath();
          ctx.roundRect(x + 3, y + 3, cell - 6, cell - 6, 6);
          ctx.stroke();
        }
      }
    }

    // Valid pawn move dots
    if (myRole === "GUEST" && state.status === "PLAYING" && state.currentTurn === 2 && mode === "PAWN") {
      const moves = getValidPawnMoves(state, 2);
      moves.forEach(m => {
        const [x, y] = cellXY(m.r, m.c);
        ctx.fillStyle = t.valid;
        ctx.globalAlpha = 0.25;
        ctx.beginPath();
        ctx.roundRect(x + 2, y + 2, cell - 4, cell - 4, 7);
        ctx.fill();
        ctx.globalAlpha = 1;
        ctx.beginPath();
        ctx.arc(x + cell / 2, y + cell / 2, cell * 0.22, 0, Math.PI * 2);
        ctx.fill();
      });
    }

    // Draw walls
    const drawWallRect = (w, fill, glow) => {
      const sr = flip ? (7 - w.r) : w.r;
      const sc = flip ? (7 - w.c) : w.c;
      let x, y, ww, wh;
      if (w.o === "H") {
        x = pad + sc * (cell + gap);
        y = pad + sr * (cell + gap) + cell + 1;
        ww = cell * 2 + gap;
        wh = gap - 2;
      } else {
        x = pad + sc * (cell + gap) + cell + 1;
        y = pad + sr * (cell + gap);
        ww = gap - 2;
        wh = cell * 2 + gap;
      }
      ctx.save();
      if (glow) {
        ctx.shadowColor = glow;
        ctx.shadowBlur = 14;
      }
      ctx.fillStyle = fill;
      ctx.beginPath();
      ctx.roundRect(x, y, ww, wh, 5);
      ctx.fill();
      ctx.restore();
    };

    parseWalls(state.walls).forEach(w => {
      const key = w.o + ":" + w.r + ":" + w.c;
      const isLast = key === lastWallKey;
      drawWallRect(w, isLast ? t.wallHi : t.wall, isLast ? t.last : null);
    });

    if (pendingWall && (mode === "H" || mode === "V")) {
      const v = validateWallClient(state, pendingWall);
      drawWallRect(pendingWall, v.ok ? t.valid : t.err, v.ok ? t.valid : t.err);
    }

    // Draw pawns with 3D sheen
    const drawPawn = (r, c, base, hi, rim, isActive) => {
      const [x, y] = cellXY(r, c);
      const cx = x + cell / 2, cy = y + cell / 2, rad = cell * 0.36;
      if (isActive && state.status === "PLAYING") {
        ctx.strokeStyle = t.accent;
        ctx.lineWidth = 4;
        ctx.beginPath();
        ctx.arc(cx, cy, rad + 6, 0, Math.PI * 2);
        ctx.stroke();
      }
      ctx.save();
      ctx.shadowColor = "rgba(0,0,0,0.45)";
      ctx.shadowBlur = 10;
      ctx.shadowOffsetY = 4;
      const grad = ctx.createRadialGradient(cx - rad * 0.3, cy - rad * 0.3, rad * 0.1, cx, cy, rad);
      grad.addColorStop(0, hi);
      grad.addColorStop(0.65, base);
      grad.addColorStop(1, rim);
      ctx.fillStyle = grad;
      ctx.beginPath();
      ctx.arc(cx, cy, rad, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();
    };

    drawPawn(state.p1Row, state.p1Col, t.p1, t.p1Hi, t.p1Rim, state.currentTurn === 1);
    drawPawn(state.p2Row, state.p2Col, t.p2, t.p2Hi, t.p2Rim, state.currentTurn === 2);
  }

  function updateClocks() {
    if (!state) return;
    let p1Ms = state.p1TimeLeftMs;
    let p2Ms = state.p2TimeLeftMs;
    if (state.status === "PLAYING" && state.timeControlSeconds > 0 && state.turnStartedAtMs > 0) {
      const elapsed = Math.max(0, (Date.now() + serverOffsetMs) - state.turnStartedAtMs);
      if (state.currentTurn === 1) p1Ms = Math.max(0, p1Ms - elapsed);
      else p2Ms = Math.max(0, p2Ms - elapsed);
    }
    const flip = isFlipped();
    const topMs = flip ? p1Ms : p2Ms;
    const botMs = flip ? p2Ms : p1Ms;
    els.topClock.textContent = formatTime(topMs, state.timeControlSeconds);
    els.botClock.textContent = formatTime(botMs, state.timeControlSeconds);
    els.topClock.classList.toggle("low", state.timeControlSeconds > 0 && topMs <= 20000);
    els.botClock.classList.toggle("low", state.timeControlSeconds > 0 && botMs <= 20000);
  }

  function renderState(st) {
    if (!st) return;
    if (st.serverNowMs) serverOffsetMs = st.serverNowMs - Date.now();
    state = st;
    applyTheme(st.theme);
    const t = THEMES[st.theme] || THEMES.CLASSIC_WOOD;
    els.specBadge.textContent = "👁 " + (st.spectatorCount || 0);

    if (st.lastReactionId && st.lastReactionId > lastSeenReactionId) {
      lastSeenReactionId = st.lastReactionId;
      if (st.lastReactionEmoji) spawnReaction(st.lastReactionEmoji, st.lastReactionSender);
    }

    if (myRole === "NONE") {
      els.joinView.classList.remove("hidden");
      els.lobbyView.classList.add("hidden");
      els.gameView.classList.add("hidden");
      const canPlay = st.status === "WAITING" && !st.guestName;
      els.joinTitle.textContent = canPlay ? "Koridor Masasına Katıl" : "Canlı Maçı İzle";
      els.joinSub.textContent = canPlay
        ? (st.hostName + " seni bekliyor! Hesap açmadan adını yazıp oyuna katıl.")
        : "Oyun 2 kişiyle dolu veya başladı. Adını yazıp canlı izleyici olarak katıl ve tepki gönder!";
      els.joinBtn.textContent = canPlay ? "Oyuna Katıl" : "👁 Canlı İzle";
      els.roleBadge.textContent = canPlay ? "Oda Açık" : "Canlı Yayın";
      return;
    }

    els.joinView.classList.add("hidden");
    els.roleBadge.textContent = myRole === "GUEST" ? ("Oyuncu: " + myName) : ("👁 İzleyici: " + myName);

    if (st.status === "WAITING") {
      els.lobbyView.classList.remove("hidden");
      els.gameView.classList.add("hidden");
      els.lobbyHostName.textContent = st.hostName;
      els.lobbyGuestName.textContent = st.guestName || "Rakip bekleniyor...";
      els.lobbyHostReady.textContent = st.hostReady ? "Hazır ✓" : "Bekliyor";
      els.lobbyHostReady.className = "ready-tag " + (st.hostReady ? "ready-yes" : "ready-no");
      els.lobbyGuestReady.textContent = st.guestReady ? "Hazır ✓" : "Bekliyor";
      els.lobbyGuestReady.className = "ready-tag " + (st.guestReady ? "ready-yes" : "ready-no");
      els.lobbyTimeTxt.textContent = st.timeControlSeconds === 0 ? "Süresiz" : (st.timeControlSeconds / 60) + " Dakika";
      els.lobbyThemeTxt.textContent = t.name;
      if (myRole === "GUEST") {
        els.readyBtn.classList.remove("hidden");
        els.readyBtn.textContent = st.guestReady ? "Hazır İptal Et" : "Hazırım! Oyunu Başlat";
      } else {
        els.readyBtn.classList.add("hidden");
      }
      return;
    }

    els.lobbyView.classList.add("hidden");
    els.gameView.classList.remove("hidden");

    const flip = isFlipped();
    const topP = flip ? 1 : 2;
    const botP = flip ? 2 : 1;
    els.topPlayerName.textContent = topP === 1 ? st.hostName : (st.guestName || "Oyuncu 2");
    els.botPlayerName.textContent = botP === 1 ? st.hostName : (st.guestName || "Oyuncu 2");
    els.topPawnDot.style.background = topP === 1 ? t.p1 : t.p2;
    els.botPawnDot.style.background = botP === 1 ? t.p1 : t.p2;
    renderWallsBar(els.topWallsBar, topP === 1 ? st.p1WallsLeft : st.p2WallsLeft);
    renderWallsBar(els.botWallsBar, botP === 1 ? st.p1WallsLeft : st.p2WallsLeft);
    els.topPlayerCard.classList.toggle("active", st.status === "PLAYING" && st.currentTurn === topP);
    els.botPlayerCard.classList.toggle("active", st.status === "PLAYING" && st.currentTurn === botP);

    if (st.status === "PLAYING") {
      els.winBox.classList.add("hidden");
      const activeName = st.currentTurn === 1 ? st.hostName : st.guestName;
      els.turnBanner.textContent = (myRole === "GUEST" && st.currentTurn === 2)
        ? "✨ Sıra Sende! Piyonunu oynat veya engel koy."
        : ("⏳ Sıra: " + activeName);
      if (myRole === "GUEST") {
        els.playerControls.classList.remove("hidden");
        const myTurn = st.currentTurn === 2;
        els.modePawnBtn.disabled = !myTurn;
        els.modeWallHBtn.disabled = !myTurn || st.p2WallsLeft <= 0;
        els.modeWallVBtn.disabled = !myTurn || st.p2WallsLeft <= 0;
      } else {
        els.playerControls.classList.add("hidden");
      }
    } else {
      els.playerControls.classList.add("hidden");
      els.confirmWallBar.classList.add("hidden");
      pendingWall = null;
      els.winBox.classList.remove("hidden");
      const winnerName = st.winner === 1 ? st.hostName : st.guestName;
      els.winTitle.textContent = "🏆 " + winnerName + " Kazandı!";
      const reasons = { GOAL: "Hedef çizgiye ulaştı!", TIMEOUT: "Süre doldu!", RESIGN: "Rakip oyundan çekildi." };
      els.winReasonTxt.textContent = reasons[st.winReason] || "";
      els.turnBanner.textContent = "";
      if (myRole === "GUEST") {
        els.rematchBtn.classList.remove("hidden");
        els.rematchBtn.disabled = st.rematchGuestRequested;
        els.rematchBtn.textContent = st.rematchGuestRequested
          ? "Rakibin Rövanş Onayı Bekleniyor..."
          : (st.rematchHostRequested ? "🔄 Rövanşı Kabul Et!" : "🔄 Tekrar Oyna (Rövanş)");
        els.rematchStatus.textContent = st.rematchHostRequested && !st.rematchGuestRequested
          ? (st.hostName + " rövanş istiyor!") : "";
      } else {
        els.rematchBtn.classList.add("hidden");
        els.rematchStatus.textContent = "Oyuncular rövanş başlatırsa canlı yayın otomatik devam edecek.";
      }
    }

    updateClocks();
    drawBoard();
  }

  async function postJson(url, body) {
    const res = await fetch(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body)
    });
    return await res.json();
  }

  els.joinBtn.addEventListener("click", async () => {
    const name = els.nameInput.value.trim();
    if (!name) { showBanner(els.joinError, "Lütfen oyunda görünecek adını yaz."); return; }
    myName = name.slice(0, 24);
    localStorage.setItem("koridor_name", myName);
    els.joinBtn.disabled = true;
    try {
      const data = await postJson("/api/join", { roomCode: ROOM_CODE, clientId, name: myName });
      if (data.error) { showBanner(els.joinError, data.error); }
      else {
        myRole = data.role;
        renderState(data.state);
      }
    } catch (e) {
      showBanner(els.joinError, "Sunucuya bağlanılamadı. Aynı Wi-Fi/Hotspot ağında olduğundan emin ol.");
    } finally { els.joinBtn.disabled = false; }
  });

  els.readyBtn.addEventListener("click", async () => {
    const data = await postJson("/api/ready", { roomCode: ROOM_CODE, clientId });
    if (data.state) renderState(data.state);
  });

  function setMode(m) {
    mode = m;
    pendingWall = null;
    els.confirmWallBar.classList.add("hidden");
    els.modePawnBtn.classList.toggle("selected", m === "PAWN");
    els.modeWallHBtn.classList.toggle("selected", m === "H");
    els.modeWallVBtn.classList.toggle("selected", m === "V");
    drawBoard();
  }
  els.modePawnBtn.addEventListener("click", () => setMode("PAWN"));
  els.modeWallHBtn.addEventListener("click", () => setMode("H"));
  els.modeWallVBtn.addEventListener("click", () => setMode("V"));
  els.cancelWallBtn.addEventListener("click", () => { pendingWall = null; els.confirmWallBar.classList.add("hidden"); drawBoard(); });

  els.confirmWallBtn.addEventListener("click", async () => {
    if (!pendingWall || !state) return;
    const v = validateWallClient(state, pendingWall);
    if (!v.ok) { showBanner(els.gameError, v.msg); return; }
    const data = await postJson("/api/move", {
      roomCode: ROOM_CODE, clientId, type: "WALL",
      row: pendingWall.r, col: pendingWall.c, orientation: pendingWall.o
    });
    if (data.error) showBanner(els.gameError, data.error);
    else { setMode("PAWN"); renderState(data.state); }
  });

  els.canvas.addEventListener("click", async (ev) => {
    if (!state || myRole !== "GUEST" || state.status !== "PLAYING" || state.currentTurn !== 2) return;
    const rect = els.canvas.getBoundingClientRect();
    const x = (ev.clientX - rect.left) * (els.canvas.width / rect.width);
    const y = (ev.clientY - rect.top) * (els.canvas.height / rect.height);
    const W = els.canvas.width;
    const pad = W * 0.045;
    const inner = W - pad * 2;
    const gap = inner * 0.022;
    const cell = (inner - gap * 8) / 9;
    const step = cell + gap;
    const flip = isFlipped();

    if (mode === "PAWN") {
      const sc = Math.floor((x - pad) / step);
      const sr = Math.floor((y - pad) / step);
      if (sr < 0 || sr > 8 || sc < 0 || sc > 8) return;
      const r = flip ? (8 - sr) : sr;
      const c = flip ? (8 - sc) : sc;
      const valid = getValidPawnMoves(state, 2);
      if (!valid.some(m => m.r === r && m.c === c)) return;
      const data = await postJson("/api/move", { roomCode: ROOM_CODE, clientId, type: "PAWN", row: r, col: c });
      if (data.error) showBanner(els.gameError, data.error);
      else renderState(data.state);
    } else {
      const sc = Math.max(0, Math.min(7, Math.round((x - pad - cell) / step)));
      const sr = Math.max(0, Math.min(7, Math.round((y - pad - cell) / step)));
      const r = flip ? (7 - sr) : sr;
      const c = flip ? (7 - sc) : sc;
      if (pendingWall && pendingWall.r === r && pendingWall.c === c && pendingWall.o === mode) {
        els.confirmWallBtn.click();
        return;
      }
      pendingWall = { r, c, o: mode };
      const v = validateWallClient(state, pendingWall);
      els.confirmWallBar.classList.remove("hidden");
      els.confirmWallBtn.disabled = !v.ok;
      if (!v.ok) showBanner(els.gameError, v.msg);
      drawBoard();
    }
  });

  els.rematchBtn.addEventListener("click", async () => {
    const data = await postJson("/api/rematch", { roomCode: ROOM_CODE, clientId });
    if (data.state) renderState(data.state);
  });

  els.resignBtn.addEventListener("click", async () => {
    if (!confirm("Oyundan çekilmek istediğine emin misin?")) return;
    const data = await postJson("/api/resign", { roomCode: ROOM_CODE, clientId });
    if (data.state) renderState(data.state);
  });

  document.getElementById("emojiBar").addEventListener("click", async (ev) => {
    const btn = ev.target.closest("[data-emoji]");
    if (!btn) return;
    const emoji = btn.getAttribute("data-emoji");
    await postJson("/api/react", { roomCode: ROOM_CODE, clientId, sender: myName || "İzleyici", emoji });
  });

  async function fetchState() {
    try {
      const res = await fetch("/api/state?room=" + encodeURIComponent(ROOM_CODE) + "&clientId=" + encodeURIComponent(clientId));
      const data = await res.json();
      if (data.state) {
        if (data.role && data.role !== "NONE") myRole = data.role;
        renderState(data.state);
      }
    } catch (_) {}
  }

  function startSSE() {
    try {
      const es = new EventSource("/api/events?room=" + encodeURIComponent(ROOM_CODE) + "&clientId=" + encodeURIComponent(clientId));
      es.onmessage = (e) => {
        try {
          const st = JSON.parse(e.data);
          renderState(st);
        } catch (_) {}
      };
      es.onerror = () => {
        es.close();
        setTimeout(startSSE, 2500);
      };
    } catch (_) {}
  }

  fetchState();
  startSSE();
  setInterval(updateClocks, 250);
  setInterval(fetchState, 2000);
})();
</script>
</body>
</html>"""
}
