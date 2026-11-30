import { parsePlacement, pieceColorAt } from "../domain/board.js";

const MAX_CHAT = 50;

/**
 * Interaction use cases of the frontend. The UI calls these methods and redraws itself with
 * the state passed to onChange. Network access only happens through the two ports (see port.js).
 */
export class GameController {
  constructor({ service, events, onChange = () => {} }) {
    this.service = service;
    this.events = events;
    this.onChange = onChange;
    this.closeEvents = null;
    this.state = {
      session: null,      // { userId, name, token }
      room: null,         // latest RoomView from the backend
      selected: null,     // square clicked first, e.g. "e2"
      rooms: [],          // recent rooms for the lobby
      chat: [],
      online: [],         // ids of the users connected to the room
      promotion: "QUEEN",
      connected: false,
      error: null,
      busy: false,
    };
  }

  // ---- Queries used by the UI

  myColor() {
    const { room, session } = this.state;
    if (!room || !session) return null;
    if (room.white?.id === session.userId) return "WHITE";
    if (room.black?.id === session.userId) return "BLACK";
    return null;
  }

  canMove() {
    const room = this.state.room;
    return room?.status === "IN_PROGRESS" && room.activeColor === this.myColor();
  }

  isOnline(player) {
    return Boolean(player) && this.state.online.includes(player.id);
  }

  outcome() {
    const room = this.state.room;
    if (room?.status !== "FINISHED") return null;
    if (room.result === "DRAW") return "Stalemate: draw";
    return `Checkmate: ${room.result === "WHITE_WINS" ? "White" : "Black"} wins`;
  }

  // ---- Use cases

  async register(name) {
    if (!name?.trim()) return this.#fail("Write a name first");
    await this.#run(async () => {
      const user = await this.service.register(name.trim());
      this.state.session = { userId: user.id, name: user.name, token: user.token };
      this.state.rooms = await this.service.listRooms();
    });
  }

  /** Brings back a session saved by the UI (e.g. after reloading the page) and its open room. */
  async restore(session, roomId) {
    this.state.session = session;
    await this.refreshRooms();
    if (roomId) await this.openRoom(roomId);
  }

  async refreshRooms() {
    await this.#run(async () => { this.state.rooms = await this.service.listRooms(); });
  }

  async createRoom() {
    if (!this.state.session) return this.#fail("Register a name first");
    await this.#run(async () => this.#enter(await this.service.createRoom(this.state.session.token)));
  }

  async joinRoom(code) {
    if (!this.state.session) return this.#fail("Register a name first");
    if (!code?.trim()) return this.#fail("Write the room code");
    await this.#run(async () =>
      this.#enter(await this.service.joinRoom(this.state.session.token, code.trim().toUpperCase())));
  }

  /** Opens any room: players resume their game, everyone else watches it or reviews its history. */
  async openRoom(roomId) {
    await this.#run(async () => this.#enter(await this.service.getRoom(roomId)));
  }

  /** Reloads the current room from the backend and reconnects the live updates. */
  async refreshRoom() {
    if (this.state.room) await this.openRoom(this.state.room.id);
  }

  /** First click selects an own piece, second click moves it (or selects another own piece). */
  async clickSquare(square) {
    const room = this.state.room;
    if (!room) return;
    const owner = pieceColorAt(parsePlacement(room.placement), square);
    const ownPiece = owner !== null && owner === this.myColor();
    if (ownPiece || !this.state.selected) {
      if (!ownPiece) return;
      if (!this.canMove()) return this.#fail(this.#whyCannotMove());
      this.state.selected = square;
      return this.#changed();
    }
    const from = this.state.selected;
    this.state.selected = null;
    await this.#run(async () => {
      this.state.room = await this.service.makeMove(
        this.state.session.token, room.id, from, square, this.state.promotion);
    });
  }

  async sendMessage(text) {
    if (!this.state.room || !text?.trim()) return;
    if (!this.myColor()) return this.#fail("Only the players can write in this room");
    await this.#run(() => this.service.sendMessage(this.state.session.token, this.state.room.id, text.trim()));
  }

  setPromotion(piece) {
    this.state.promotion = piece;
    this.#changed();
  }

  leaveRoom() {
    this.closeEvents?.();
    Object.assign(this.state, { room: null, selected: null, chat: [], online: [], connected: false });
    return this.refreshRooms();
  }

  /** Called by the RoomEvents adapter for every event of the current room. */
  receiveEvent(event) {
    if (!this.state.room) return;
    if (event.type === "chat") {
      this.state.chat = [...this.state.chat, event.message].slice(-MAX_CHAT);
    } else if (event.type === "presence") {
      this.state.online = event.online;
    } else if (event.room?.id === this.state.room.id) {
      this.state.room = event.room;
      this.state.selected = null;
    }
    this.#changed();
  }

  // ---- Internals

  #enter(room) {
    const sameRoom = this.state.room?.id === room.id;
    this.closeEvents?.();
    Object.assign(this.state, { room, selected: null, connected: true, chat: sameRoom ? this.state.chat : [] });
    this.closeEvents = this.events.connect(room.id, this.state.session?.token,
      (event) => this.receiveEvent(event),
      () => { this.state.connected = false; this.#fail("Connection lost. Press Refresh."); });
  }

  #whyCannotMove() {
    const status = this.state.room.status;
    if (status === "FINISHED") return "The game is over";
    if (status === "WAITING_FOR_OPPONENT") return "Wait for an opponent";
    return "It is not your turn";
  }

  async #run(action) {
    Object.assign(this.state, { busy: true, error: null });
    this.#changed();
    try {
      await action();
    } catch (error) {
      // An unknown token means the backend forgot us (e.g. new database): ask for the name again.
      if (error.code === "unauthorized") this.state.session = null;
      this.state.error = error.code === "unauthorized" ? "Your session expired. Enter your name again." : error.message;
    } finally {
      this.state.busy = false;
      this.#changed();
    }
  }

  #fail(message) {
    this.state.error = message;
    this.#changed();
  }

  #changed() {
    this.onChange({ ...this.state });
  }
}
