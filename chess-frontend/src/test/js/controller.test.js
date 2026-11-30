import { test } from "node:test";
import assert from "node:assert/strict";
import { GameController } from "../../main/resources/web/js/application/game-controller.js";

const START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR";
const alice = { id: "u1", name: "Alice", token: "t1" };

function room(overrides = {}) {
  return {
    id: "r1", code: "ROOM01", status: "IN_PROGRESS", check: false, result: null,
    white: { id: "u1", name: "Alice" }, black: { id: "u2", name: "Bob" },
    activeColor: "WHITE", placement: START, moves: [], ...overrides,
  };
}

/** Test double of the GameService port: records every call and returns canned answers. */
function fakeService(answers = {}) {
  const calls = [];
  const method = (name, value) => async (...args) => {
    calls.push([name, ...args]);
    if (answers[name] instanceof Error) throw answers[name];
    return answers[name] ?? value;
  };
  return {
    calls,
    called: (name) => calls.filter(([n]) => n === name),
    register: method("register", alice),
    listRooms: method("listRooms", []),
    createRoom: method("createRoom", room({ status: "WAITING_FOR_OPPONENT", black: null })),
    joinRoom: method("joinRoom", room()),
    getRoom: method("getRoom", room()),
    makeMove: method("makeMove", room({ activeColor: "BLACK" })),
    sendMessage: method("sendMessage", {}),
  };
}

/** Test double of the RoomEvents port: lets the test push events or simulate a disconnection. */
function fakeEvents() {
  const events = {
    connections: 0, closed: 0,
    connect(roomId, token, onEvent, onClose) {
      events.connections++;
      Object.assign(events, { token, push: onEvent, drop: onClose });
      return () => events.closed++;
    },
  };
  return events;
}

async function inRoom(answers = {}) {
  const service = fakeService(answers);
  const events = fakeEvents();
  const controller = new GameController({ service, events });
  await controller.register("Alice");
  await controller.joinRoom("ROOM01");
  return { controller, service, events };
}

test("register stores the session", async () => {
  const controller = new GameController({ service: fakeService(), events: fakeEvents() });
  await controller.register("  Alice ");
  assert.equal(controller.state.session.token, "t1");
});

test("rooms require a registered name", async () => {
  const service = fakeService();
  const controller = new GameController({ service, events: fakeEvents() });
  await controller.createRoom();
  assert.equal(controller.state.error, "Register a name first");
  assert.equal(service.calls.length, 0);
});

test("join normalises the code and connects the live updates with the token", async () => {
  const { service, events } = await inRoom();
  assert.deepEqual(service.called("joinRoom")[0], ["joinRoom", "t1", "ROOM01"]);
  assert.equal(events.connections, 1);
  assert.equal(events.token, "t1");
});

test("anyone can open a room to watch it, but only players move or chat", async () => {
  const strangers = room({ white: { id: "x", name: "Xavi" }, black: { id: "y", name: "Yan" } });
  const service = fakeService({ getRoom: strangers });
  const controller = new GameController({ service, events: fakeEvents() });
  await controller.register("Alice");
  await controller.openRoom("r1");
  assert.equal(controller.myColor(), null);
  await controller.clickSquare("e2");
  assert.equal(controller.state.selected, null);
  await controller.sendMessage("hi");
  assert.equal(controller.state.error, "Only the players can write in this room");
  assert.equal(service.called("sendMessage").length, 0);
});

test("restore brings back the session and reopens the saved room", async () => {
  const service = fakeService();
  const events = fakeEvents();
  const controller = new GameController({ service, events });
  await controller.restore({ userId: "u1", name: "Alice", token: "t1" }, "r1");
  assert.deepEqual(service.called("getRoom")[0], ["getRoom", "r1"]);
  assert.equal(controller.myColor(), "WHITE");
  assert.equal(events.token, "t1");
});

test("an unknown token drops the session and asks for the name again", async () => {
  const expired = Object.assign(new Error("Missing or invalid token"), { code: "unauthorized" });
  const service = fakeService({ createRoom: expired });
  const controller = new GameController({ service, events: fakeEvents() });
  await controller.register("Alice");
  await controller.createRoom();
  assert.equal(controller.state.session, null);
  assert.equal(controller.state.error, "Your session expired. Enter your name again.");
});

test("presence events tell who is online", async () => {
  const { controller, events } = await inRoom();
  events.push({ type: "presence", online: ["u1"] });
  assert.equal(controller.isOnline({ id: "u1" }), true);
  assert.equal(controller.isOnline({ id: "u2" }), false);
});

test("two clicks send the move with token, room and promotion piece", async () => {
  const { controller, service } = await inRoom();
  controller.setPromotion("KNIGHT");
  await controller.clickSquare("e2");
  assert.equal(controller.state.selected, "e2");
  await controller.clickSquare("e4");
  assert.deepEqual(service.called("makeMove")[0], ["makeMove", "t1", "r1", "e2", "e4", "KNIGHT"]);
  assert.equal(controller.state.room.activeColor, "BLACK");
});

test("a second own piece changes the selection; opponent pieces are ignored", async () => {
  const { controller, service } = await inRoom();
  await controller.clickSquare("e7");
  assert.equal(controller.state.selected, null);
  await controller.clickSquare("e2");
  await controller.clickSquare("d2");
  assert.equal(controller.state.selected, "d2");
  assert.equal(service.called("makeMove").length, 0);
});

test("out of turn and finished games are refused without calling the backend", async () => {
  const waiting = await inRoom({ joinRoom: room({ activeColor: "BLACK" }) });
  await waiting.controller.clickSquare("e2");
  assert.equal(waiting.controller.state.error, "It is not your turn");

  const finished = await inRoom({ joinRoom: room({ status: "FINISHED", result: "BLACK_WINS", check: true }) });
  assert.equal(finished.controller.outcome(), "Checkmate: Black wins");
  await finished.controller.clickSquare("e2");
  assert.equal(finished.controller.state.error, "The game is over");
  assert.equal(finished.service.called("makeMove").length, 0);
});

test("stalemate is a draw", async () => {
  const { controller } = await inRoom({ joinRoom: room({ status: "FINISHED", result: "DRAW" }) });
  assert.equal(controller.outcome(), "Stalemate: draw");
});

test("backend errors are shown, not thrown", async () => {
  const error = Object.assign(new Error("pawn cannot move from e2 to e5"), { code: "illegal_move" });
  const { controller } = await inRoom({ makeMove: error });
  await controller.clickSquare("e2");
  await controller.clickSquare("e5");
  assert.equal(controller.state.error, "pawn cannot move from e2 to e5");
  assert.equal(controller.state.busy, false);
});

test("events update the board and the chat; other rooms are ignored", async () => {
  const { controller, events } = await inRoom();
  events.push({ type: "move_played", room: room({ moves: [{ ply: 1 }] }) });
  events.push({ type: "move_played", room: room({ id: "other" }) });
  events.push({ type: "chat", message: { author: "Bob", text: "hi" } });
  assert.equal(controller.state.room.id, "r1");
  assert.equal(controller.state.room.moves.length, 1);
  assert.deepEqual(controller.state.chat, [{ author: "Bob", text: "hi" }]);
});

test("sending a chat message calls the port with the room and token", async () => {
  const { controller, service } = await inRoom();
  await controller.sendMessage("  good luck ");
  assert.deepEqual(service.called("sendMessage")[0], ["sendMessage", "t1", "r1", "good luck"]);
});

test("a lost connection is reported and Refresh reloads the room and reconnects", async () => {
  const { controller, service, events } = await inRoom();
  events.push({ type: "chat", message: { author: "Bob", text: "hi" } });
  events.drop();
  assert.equal(controller.state.connected, false);
  assert.equal(controller.state.error, "Connection lost. Press Refresh.");

  await controller.refreshRoom();
  assert.deepEqual(service.called("getRoom")[0], ["getRoom", "r1"]);
  assert.equal(events.connections, 2);
  assert.equal(events.closed, 1, "the old connection is closed");
  assert.equal(controller.state.connected, true);
  assert.equal(controller.state.chat.length, 1, "chat kept when refreshing the same room");
});

test("leaving closes the live updates and clears the room", async () => {
  const { controller, events } = await inRoom();
  controller.leaveRoom();
  assert.equal(events.closed, 1);
  assert.equal(controller.state.room, null);
});
