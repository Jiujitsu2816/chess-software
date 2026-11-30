// Composition root of the frontend: chooses the adapters, wires the DOM to the controller,
// redraws the page on every state change and keeps the session across page reloads.
import { BACKEND_URL } from "/config.js";
import { HttpGameService } from "../adapter/http-game-service.js";
import { RoomEventsAdapter } from "../adapter/room-events.js";
import { GameController } from "../application/game-controller.js";
import { renderBoard } from "./board-view.js";

const $ = (id) => document.getElementById(id);
const SAVED = "chess-session";  // sessionStorage: one session per browser tab
const PROMOTION_LETTER = { QUEEN: "Q", ROOK: "R", BISHOP: "B", KNIGHT: "N" };
const STATUS_TEXT = { WAITING_FOR_OPPONENT: "waiting", IN_PROGRESS: "playing", FINISHED: "finished" };

const controller = new GameController({
  service: new HttpGameService(BACKEND_URL),
  events: new RoomEventsAdapter(BACKEND_URL),
  onChange: render,
});

function onSubmit(formId, inputId, action) {
  $(formId).addEventListener("submit", (event) => {
    event.preventDefault();
    action($(inputId).value);
    if (formId === "chat-form") $(inputId).value = "";
  });
}

onSubmit("register-form", "name", (name) => controller.register(name));
onSubmit("join-form", "code", (code) => controller.joinRoom(code));
onSubmit("chat-form", "chat-text", (text) => controller.sendMessage(text));
$("create-room").addEventListener("click", () => controller.createRoom());
$("refresh-rooms").addEventListener("click", () => controller.refreshRooms());
$("refresh-room").addEventListener("click", () => controller.refreshRoom());
$("leave-room").addEventListener("click", () => controller.leaveRoom());
$("promotion").addEventListener("change", (event) => controller.setPromotion(event.target.value));

const saved = load();
if (saved?.session) controller.restore(saved.session, saved.roomId);
else controller.refreshRooms();

function render(state) {
  save({ session: state.session, roomId: state.room?.id });
  $("register-form").hidden = Boolean(state.session);
  $("who").textContent = state.session ? `Signed in as ${state.session.name}` : "Choose a name to create or join rooms.";
  $("error").textContent = state.error ?? "";
  $("busy").hidden = !state.busy;
  $("lobby").hidden = Boolean(state.room);
  $("room-panel").hidden = !state.room;
  if (state.room) renderRoom(state);
  else renderRooms(state);
}

function renderRoom(state) {
  const room = state.room;
  const me = controller.myColor();
  const outcome = controller.outcome();
  const lastMove = room.moves.at(-1);
  $("room-code").textContent = room.code;
  $("connection").textContent = state.connected ? "live" : "offline";
  $("connection").className = state.connected ? "badge live" : "badge";
  $("players").innerHTML = `White: ${player(room.white)} · Black: ${room.black ? player(room.black) : "waiting for an opponent"}`;
  $("you").textContent = me ? `You play ${me.toLowerCase()}` : "You are watching";
  $("turn").textContent = outcome ?? turnText(room);
  $("room-panel").classList.toggle("finished", Boolean(outcome));
  $("room-panel").classList.toggle("in-check", room.check && !outcome);
  $("promotion").value = state.promotion;
  $("promotion-row").hidden = !me || Boolean(outcome);
  $("chat-column").hidden = !me;
  renderBoard($("board"), room.placement, {
    selected: state.selected,
    highlighted: lastMove ? [lastMove.from, lastMove.to] : [],
    flipped: me === "BLACK",
    onSquareClick: (square) => controller.clickSquare(square),
  });
  $("moves").innerHTML = room.moves.map((move) =>
    `<li>${move.color.toLowerCase()} ${move.from}-${move.to}${move.promotion ? "=" + PROMOTION_LETTER[move.promotion] : ""}</li>`)
    .join("") || "<li>No moves yet</li>";
  $("chat").innerHTML = state.chat.map((message) =>
    `<li><strong>${escapeHtml(message.author)}:</strong> ${escapeHtml(message.text)}</li>`).join("");
}

function player(view) {
  const online = controller.isOnline(view);
  return `${escapeHtml(view.name)} <span class="dot ${online ? "on" : ""}" title="${online ? "online" : "offline"}"></span>` +
    (online ? "" : ` <span class="muted">(offline)</span>`);
}

function turnText(room) {
  if (room.status === "WAITING_FOR_OPPONENT") return "Share the room code. The game starts when a second player joins.";
  const turn = controller.canMove() ? "Your turn." : `${room.activeColor === "WHITE" ? "White" : "Black"} to move.`;
  return room.check ? `${turn} Check!` : turn;
}

function renderRooms(state) {
  const signedIn = Boolean(state.session);
  $("rooms").innerHTML = state.rooms.map((room) => {
    const players = `${escapeHtml(room.white)} vs ${room.black ? escapeHtml(room.black) : "…"}`;
    const mine = signedIn && [room.white, room.black].includes(state.session.name);
    const joinable = room.status === "WAITING_FOR_OPPONENT" && signedIn && !mine;
    const button = joinable
      ? `<button type="button" data-code="${room.code}">Join</button>`
      : `<button type="button" class="secondary" data-id="${room.id}">Open</button>`;
    return `<li><span><strong class="code">${room.code}</strong> ${players}` +
      `<span class="muted"> · ${STATUS_TEXT[room.status]}, ${room.moves} moves</span></span>${button}</li>`;
  }).join("") || "<li>No rooms yet</li>";
  $("rooms").querySelectorAll("button[data-code]").forEach((button) =>
    button.addEventListener("click", () => controller.joinRoom(button.dataset.code)));
  $("rooms").querySelectorAll("button[data-id]").forEach((button) =>
    button.addEventListener("click", () => controller.openRoom(button.dataset.id)));
  $("create-room").disabled = !signedIn;
  $("join-form").querySelector("button").disabled = !signedIn;
}

function load() {
  try { return JSON.parse(sessionStorage.getItem(SAVED)); } catch { return null; }
}

function save(value) {
  try { sessionStorage.setItem(SAVED, JSON.stringify(value)); } catch { /* storage unavailable: no restore */ }
}

function escapeHtml(text) {
  return String(text).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}
