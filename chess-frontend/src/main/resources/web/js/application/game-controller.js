import { pieceColorAt, parsePlacement } from "../domain/board.js";
import { REQUIRED_SERVICE_METHODS } from "./port.js";

/**
 * Interaction use cases of the frontend. The UI calls these methods and renders the state
 * it receives through onChange. It never builds requests itself.
 */
export class GameController {
  #service;
  #events;
  #onChange;
  #closeEvents = null;
  #state = {
    session: null,      // { userId, name, token } after registering
    room: null,         // latest RoomView
    selected: null,     // square chosen by the user, e.g. "e2"
    openRooms: [],
    promotion: "QUEEN", // piece chosen when a pawn reaches the last rank
    error: null,
    busy: false,
  };

  constructor({ service, events, onChange = () => {} }) {
    for (const method of REQUIRED_SERVICE_METHODS) {
      if (typeof service[method] !== "function") throw new Error(`Service lacks ${method}()`);
    }
    this.#service = service;
    this.#events = events;
    this.#onChange = onChange;
  }

  get state() {
    return { ...this.#state };
  }

  /** Colour of the signed-in user in the current room, or null. */
  myColor() {
    const { room, session } = this.#state;
    if (!room || !session) return null;
    if (room.white && room.white.id === session.userId) return "WHITE";
    if (room.black && room.black.id === session.userId) return "BLACK";
    return null;
  }

  canMove() {
    const { room } = this.#state;
    return Boolean(room) && room.status === "IN_PROGRESS" && room.activeColor === this.myColor();
  }

  /** Result text once the game is over, or null. */
  outcome() {
    const { room } = this.#state;
    if (!room || room.status !== "FINISHED") return null;
    if (room.result === "DRAW") return "Stalemate: draw";
    const winner = room.result === "WHITE_WINS" ? "White" : "Black";
    return `Checkmate: ${winner} wins`;
  }

  setPromotion(piece) {
    if (["QUEEN", "ROOK", "BISHOP", "KNIGHT"].includes(piece)) this.#state.promotion = piece;
    this.#changed();
  }

  async register(name) {
    const clean = (name || "").trim();
    if (!clean) return this.#fail("Write a name first");
    await this.#run(async () => {
      const user = await this.#service.register(clean);
      this.#state.session = { userId: user.id, name: user.name, token: user.token };
      this.#state.openRooms = await this.#service.listRooms();
    });
  }

  async createRoom() {
    await this.#requireSession(() => this.#run(async () => {
      this.#attach(await this.#service.createRoom(this.#state.session.token));
      this.#state.openRooms = await this.#service.listRooms();
    }));
  }

  async joinRoom(code) {
    const clean = (code || "").trim().toUpperCase();
    if (!clean) return this.#fail("Write the room code");
    await this.#requireSession(() => this.#run(async () => {
      this.#attach(await this.#service.joinRoom(this.#state.session.token, clean));
    }));
  }

  async refreshRooms() {
    await this.#run(async () => {
      this.#state.openRooms = await this.#service.listRooms();
    });
  }

  /** Interaction use case: first click selects a own piece, second click moves it. */
  async clickSquare(square) {
    const room = this.#state.room;
    if (!room) return;
    const owner = pieceColorAt(parsePlacement(room.placement), square);
    const ownPiece = owner !== null && owner === this.myColor();
    if (!this.#state.selected || ownPiece) {
      if (!ownPiece) return;
      if (!this.canMove()) return this.#fail(this.#whyCannotMove(room));
      this.#state.selected = square;
      this.#changed();
      return;
    }
    const from = this.#state.selected;
    this.#state.selected = null;
    if (from === square) return this.#changed();
    await this.#run(async () => {
      this.#state.room = await this.#service.makeMove(
        this.#state.session.token, room.id, from, square, this.#state.promotion);
    });
  }

  /** Called by the events adapter. Keeps the board in sync with the other player. */
  receiveEvent(event) {
    if (event && event.room && this.#state.room && event.room.id === this.#state.room.id) {
      this.#state.room = event.room;
      this.#state.selected = null;
      this.#changed();
    }
  }

  leaveRoom() {
    this.#closeEvents?.();
    this.#closeEvents = null;
    this.#state.room = null;
    this.#state.selected = null;
    this.#changed();
  }

  #whyCannotMove(room) {
    if (room.status === "FINISHED") return "The game is over";
    if (room.status === "WAITING_FOR_OPPONENT") return "Wait for an opponent";
    return "It is not your turn";
  }

  #attach(room) {
    this.#closeEvents?.();
    this.#state.room = room;
    this.#state.selected = null;
    this.#closeEvents = this.#events.connect(room.id, (event) => this.receiveEvent(event));
  }

  async #requireSession(action) {
    if (!this.#state.session) return this.#fail("Register a name first");
    return action();
  }

  async #run(action) {
    this.#state.busy = true;
    this.#state.error = null;
    this.#changed();
    try {
      await action();
    } catch (error) {
      this.#state.error = error.message || String(error);
    } finally {
      this.#state.busy = false;
      this.#changed();
    }
  }

  #fail(message) {
    this.#state.error = message;
    this.#changed();
  }

  #changed() {
    this.#onChange(this.state);
  }
}
