// Composition root of the frontend: chooses the adapters, wires the DOM to the controller
// and redraws the page whenever the controller state changes.
import { HttpGameService } from "../adapter/http-game-service.js";
import { RoomEventsAdapter } from "../adapter/room-events.js";
import { GameController } from "../application/game-controller.js";
import { renderBoard } from "./board-view.js";

const $ = (id) => document.getElementById(id);
const PROMOTION_LETTER = { QUEEN: "Q", ROOK: "R", BISHOP: "B", KNIGHT: "N" };
let controller;

function connectTo(baseUrl) {
  controller?.leaveRoom();
  controller = new GameController({
    service: new HttpGameService(baseUrl),
    events: new RoomEventsAdapter(baseUrl),
    onChange: render,
  });
}

function onSubmit(formId, inputId, action) {
  $(formId).addEventListener("submit", (event) => {
    event.preventDefault();
    action($(inputId).value);
    if (formId === "chat-form") $(inputId).value = "";
  });
}

$("backend-url").value = "http://localhost:7070";
$("backend-url").addEventListener("change", (event) => connectTo(event.target.value.trim()));
onSubmit("register-form", "name", (name) => controller.register(name));
onSubmit("join-form", "code", (code) => controller.joinRoom(code));
onSubmit("chat-form", "chat-text", (text) => controller.sendMessage(text));
$("create-room").addEventListener("click", () => controller.createRoom());
$("refresh-rooms").addEventListener("click", () => controller.refreshRooms());
$("refresh-room").addEventListener("click", () => controller.refreshRoom());
$("leave-room").addEventListener("click", () => controller.leaveRoom());
$("promotion").addEventListener("change", (event) => controller.setPromotion(event.target.value));
connectTo($("backend-url").value);

function render(state) {
  $("who").textContent = state.session ? `Signed in as ${state.session.name}` : "Not signed in";
  $("error").textContent = state.error ?? "";
  $("busy").hidden = !state.busy;
  $("lobby").hidden = Boolean(state.room);
  $("room-panel").hidden = !state.room;
  renderOpenRooms(state.openRooms, Boolean(state.session));
  if (state.room) renderRoom(state);
}

function renderRoom(state) {
  const room = state.room;
  const outcome = controller.outcome();
  $("room-code").textContent = room.code;
  $("connection").textContent = state.connected ? "live" : "offline";
  $("connection").className = state.connected ? "badge live" : "badge";
  $("players").textContent = `White: ${room.white.name} · Black: ${room.black?.name ?? "waiting for an opponent"}`;
  $("you").textContent = controller.myColor() ? `You play ${controller.myColor().toLowerCase()}` : "";
  $("turn").textContent = outcome ?? turnText(room);
  $("room-panel").classList.toggle("finished", Boolean(outcome));
  $("room-panel").classList.toggle("in-check", room.check && !outcome);
  $("promotion").value = state.promotion;
  renderBoard($("board"), room.placement, { selected: state.selected, onSquareClick: (sq) => controller.clickSquare(sq) });
  $("moves").innerHTML = room.moves.map((move) =>
    `<li>${move.color.toLowerCase()} ${move.from}-${move.to}${move.promotion ? "=" + PROMOTION_LETTER[move.promotion] : ""}</li>`)
    .join("") || "<li>No moves yet</li>";
  $("chat").innerHTML = state.chat.map((message) =>
    `<li><strong>${escapeHtml(message.author)}:</strong> ${escapeHtml(message.text)}</li>`).join("");
}

function turnText(room) {
  if (room.status === "WAITING_FOR_OPPONENT") return "Share the room code. The game starts when a second player joins.";
  const turn = controller.canMove() ? "Your turn." : `Waiting for ${room.activeColor.toLowerCase()}.`;
  return room.check ? `${turn} Check!` : turn;
}

function renderOpenRooms(rooms, signedIn) {
  $("open-rooms").innerHTML = rooms.map((room) =>
    `<li><span>${escapeHtml(room.hostName)} · <strong>${room.code}</strong></span>` +
    `<button type="button" data-code="${room.code}" ${signedIn ? "" : "disabled"}>Join</button></li>`)
    .join("") || "<li>No open rooms right now</li>";
  $("open-rooms").querySelectorAll("button[data-code]").forEach((button) =>
    button.addEventListener("click", () => controller.joinRoom(button.dataset.code)));
}

function escapeHtml(text) {
  return String(text).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}
