import { test } from "node:test";
import assert from "node:assert/strict";
import { GameController } from "../../main/resources/web/js/application/game-controller.js";

const START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR";
const alice = { id: "u1", name: "Alice", token: "t1" };
const bob = { id: "u2", name: "Bob", token: "t2" };

function room(overrides = {}) {
  return {
    id: "r1", code: "ROOM01", status: "IN_PROGRESS",
    white: { id: "u1", name: "Alice" }, black: { id: "u2", name: "Bob" },
    activeColor: "WHITE", placement: START, moves: [], ...overrides,
  };
}

/** Test double of the GameService port: records calls, returns canned answers. */
function fakeService(answers = {}) {
  const calls = [];
  const record = (name, value) => async (...args) => {
    calls.push([name, ...args]);
    if (answers[name] instanceof Error) throw answers[name];
    return answers[name] ?? value;
  };
  return {
    calls,
    register: record("register", alice),
    createRoom: record("createRoom", room({ status: "WAITING_FOR_OPPONENT", black: null })),
    joinRoom: record("joinRoom", room()),
    listRooms: record("listRooms", []),
    getRoom: record("getRoom", room()),
    makeMove: record("makeMove", room({ activeColor: "BLACK", placement: START })),
    history: record("history", []),
  };
}

/** Test double of the RoomEvents port: keeps the last callback so tests can push events. */
function fakeEvents() {
  const events = { onEvent: null, closed: 0, connect(roomId, onEvent) { events.onEvent = onEvent; return () => events.closed++; } };
  return events;
}

function controllerWith(service, events = fakeEvents()) {
  return { controller: new GameController({ service, events }), events };
}

test("register stores the session and lists rooms", async () => {
  const service = fakeService();
  const { controller } = controllerWith(service);
  await controller.register("  Alice ");
  assert.equal(service.calls[0][1], "Alice");
  assert.equal(controller.state.session.token, "t1");
  assert.equal(controller.state.error, null);
});

test("creating a room requires a session", async () => {
  const service = fakeService();
  const { controller } = controllerWith(service);
  await controller.createRoom();
  assert.equal(controller.state.error, "Register a name first");
  assert.equal(service.calls.length, 0);
});

test("create then join by code, normalising the code", async () => {
  const service = fakeService();
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.createRoom();
  assert.equal(controller.state.room.code, "ROOM01");
  await controller.joinRoom(" room01 ");
  const join = service.calls.find(([name]) => name === "joinRoom");
  assert.deepEqual(join, ["joinRoom", "t1", "ROOM01"]);
});

test("first click selects own piece, second click sends the move with the room id and token", async () => {
  const service = fakeService({ joinRoom: room() });
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  await controller.clickSquare("e2");
  assert.equal(controller.state.selected, "e2");
  await controller.clickSquare("e4");
  const move = service.calls.find(([name]) => name === "makeMove");
  assert.deepEqual(move, ["makeMove", "t1", "r1", "e2", "e4", "QUEEN"]);
  assert.equal(controller.state.selected, null);
});

test("refuses to select an own piece out of turn without calling the backend", async () => {
  const service = fakeService({ joinRoom: room({ white: { id: "u2", name: "Bob" }, black: { id: "u1", name: "Alice" } }) });
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  await controller.clickSquare("e7");
  assert.equal(controller.state.error, "It is not your turn");
  assert.equal(controller.state.selected, null);
  assert.equal(service.calls.filter(([name]) => name === "makeMove").length, 0);
});

test("a second own piece replaces the selection instead of sending an illegal move", async () => {
  const service = fakeService({ joinRoom: room() });
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  await controller.clickSquare("e2");
  await controller.clickSquare("d2");
  assert.equal(controller.state.selected, "d2");
  assert.equal(service.calls.filter(([name]) => name === "makeMove").length, 0);
});

test("server errors are shown to the user, not thrown", async () => {
  const error = Object.assign(new Error("e2 cannot move to e5"), { code: "illegal_move" });
  const service = fakeService({ joinRoom: room(), makeMove: error });
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  await controller.clickSquare("e2");
  await controller.clickSquare("e5");
  assert.equal(controller.state.error, "e2 cannot move to e5");
  assert.equal(controller.state.busy, false);
});

test("events from the other player update the board and the view", async () => {
  const service = fakeService({ joinRoom: room() });
  const { controller, events } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  events.onEvent({ type: "move_played", room: room({ activeColor: "WHITE", moves: [{ ply: 1 }] }) });
  assert.equal(controller.state.room.moves.length, 1);
  assert.equal(controller.canMove(), true);
  events.onEvent({ type: "move_played", room: room({ id: "other" }) });
  assert.equal(controller.state.room.id, "r1", "events for other rooms are ignored");
});

test("leaving a room closes the events connection", async () => {
  const service = fakeService({ joinRoom: room() });
  const { controller, events } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  controller.leaveRoom();
  assert.equal(events.closed, 1);
  assert.equal(controller.state.room, null);
});

test("clicking an opponent piece is ignored", async () => {
  const service = fakeService({ joinRoom: room() });
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  await controller.clickSquare("e7");
  assert.equal(controller.state.selected, null);
  assert.equal(controller.state.error, null);
});

test("the controller refuses a service that lacks a port method", () => {
  assert.throws(() => new GameController({ service: { register() {} }, events: fakeEvents() }), /lacks/);
});

test("the chosen promotion piece is sent with the move", async () => {
  const service = fakeService({ joinRoom: room() });
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  controller.setPromotion("KNIGHT");
  await controller.clickSquare("e2");
  await controller.clickSquare("e4");
  const move = service.calls.find(([name]) => name === "makeMove");
  assert.equal(move[5], "KNIGHT");
});

test("a finished game blocks moves and reports the winner", async () => {
  const finished = room({ status: "FINISHED", result: "BLACK_WINS", endReason: "CHECKMATE", check: true });
  const service = fakeService({ joinRoom: finished });
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  assert.equal(controller.outcome(), "Checkmate: Black wins");
  assert.equal(controller.canMove(), false);
  await controller.clickSquare("e2");
  assert.equal(controller.state.error, "The game is over");
  assert.equal(service.calls.filter(([name]) => name === "makeMove").length, 0);
});

test("stalemate is reported as a draw", async () => {
  const service = fakeService({ joinRoom: room({ status: "FINISHED", result: "DRAW", endReason: "STALEMATE" }) });
  const { controller } = controllerWith(service);
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  assert.equal(controller.outcome(), "Stalemate: draw");
});
