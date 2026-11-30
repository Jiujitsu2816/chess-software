// Composition root and DOM wiring: the only place that knows which adapters are used.
import { HttpGameService } from "../adapter/http-game-service.js";
import { RoomEventsAdapter } from "../adapter/room-events.js";
import { GameController } from "../application/game-controller.js";
import { renderBoard } from "./board-view.js";

const $ = (id) => document.getElementById(id);
const DEFAULT_BACKEND = "http://localhost:7070";

const backendInput = $("backend-url");
backendInput.value = DEFAULT_BACKEND;

let controller = null;
function connectTo(baseUrl) {
  controller?.leaveRoom();
  controller = new GameController({
    service: new HttpGameService(baseUrl),
    events: new RoomEventsAdapter(baseUrl),
    onChange: render,
  });
}
connectTo(DEFAULT_BACKEND);

backendInput.addEventListener("change", () => connectTo(backendInput.value.trim() || DEFAULT_BACKEND));
$("register-form").addEventListener("submit", (event) => {
  event.preventDefault();
  controller.register($("name").value);
});
$("create-room").addEventListener("click", () => controller.createRoom());
$("join-form").addEventListener("submit", (event) => {
  event.preventDefault();
  controller.joinRoom($("code").value);
});
$("refresh-rooms").addEventListener("click", () => controller.refreshRooms());
$("leave-room").addEventListener("click", () => controller.leaveRoom());
$("promotion").addEventListener("change", (event) => controller.setPromotion(event.target.value));

function render(state) {
  $("who").textContent = state.session ? `Signed in as ${state.session.name}` : "Not signed in";
  $("error").textContent = state.error || "";
  $("busy").hidden = !state.busy;

  const room = state.room;
  $("room-panel").hidden = !room;
  $("lobby").hidden = Boolean(room);
  if (room) {
    $("room-code").textContent = room.code;
    $("players").textContent =
      `White: ${room.white?.name ?? "-"}   Black: ${room.black?.name ?? "waiting for an opponent"}`;
    const mine = controller.myColor();
    const outcome = controller.outcome();
    const check = room.check && !outcome ? " Check!" : "";
    $("turn").textContent = outcome
      ?? (room.status === "WAITING_FOR_OPPONENT"
        ? "Share the room code. The game starts when a second player joins."
        : (controller.canMove() ? "Your turn." : `Waiting for ${room.activeColor.toLowerCase()}.`) + check);
    $("room-panel").classList.toggle("finished", Boolean(outcome));
    $("room-panel").classList.toggle("in-check", Boolean(check));
    $("promotion").value = state.promotion;
    $("you").textContent = mine ? `You play ${mine.toLowerCase()}` : "You are spectating";
    renderBoard($("board"), room.placement, {
      selected: state.selected,
      onSquareClick: (square) => controller.clickSquare(square),
    });
    $("moves").innerHTML = room.moves.length
      ? room.moves.map((move) => `<li>${move.color.toLowerCase()} ${describeMove(move)}</li>`).join("")
      : "<li>No moves yet</li>";
  }

  renderRooms(state.openRooms, Boolean(state.session));
}

function renderRooms(rooms, signedIn) {
  const list = $("open-rooms");
  list.innerHTML = rooms.length
    ? rooms.map((room) =>
        `<li><span>${escapeHtml(room.hostName)} · code <strong>${room.code}</strong></span>` +
        `<button type="button" data-code="${room.code}" ${signedIn ? "" : "disabled"}>Join</button></li>`).join("")
    : "<li>No open rooms right now</li>";
  list.querySelectorAll("button[data-code]").forEach((button) =>
    button.addEventListener("click", () => controller.joinRoom(button.dataset.code)));
}

const PROMOTION_LETTER = { QUEEN: "Q", ROOK: "R", BISHOP: "B", KNIGHT: "N" };

function describeMove(move) {
  const base = `${move.from}-${move.to}`;
  return move.promotion ? `${base}=${PROMOTION_LETTER[move.promotion]}` : base;
}

function escapeHtml(text) {
  return String(text).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}
