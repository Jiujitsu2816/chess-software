import { test } from "node:test";
import assert from "node:assert/strict";
import { RoomEventsAdapter } from "../../main/resources/web/js/adapter/room-events.js";

class FakeSocket {
  static last = null;
  constructor(url) { this.url = url; this.closed = false; FakeSocket.last = this; }
  close() { this.closed = true; }
  emit(data) { this.onmessage({ data }); }
}

test("connects to /ws with the room id and token, and parses JSON frames", () => {
  const adapter = new RoomEventsAdapter("http://localhost:7070", FakeSocket);
  const received = [];
  const close = adapter.connect("room 1", "tok", (event) => received.push(event));
  assert.equal(FakeSocket.last.url, "ws://localhost:7070/ws?roomId=room+1&token=tok");
  FakeSocket.last.emit('{"type":"move_played","room":{"id":"room 1"}}');
  FakeSocket.last.emit("not json");
  assert.deepEqual(received, [{ type: "move_played", room: { id: "room 1" } }]);
  close();
  assert.equal(FakeSocket.last.closed, true);
});

test("reports a drop to onClose, but not when we close it ourselves", () => {
  const adapter = new RoomEventsAdapter("http://localhost:7070", FakeSocket);
  let drops = 0;
  adapter.connect("r1", null, () => {}, () => drops++);
  assert.equal(FakeSocket.last.url, "ws://localhost:7070/ws?roomId=r1", "spectators connect without a token");
  FakeSocket.last.onclose();
  assert.equal(drops, 1);
  const close = adapter.connect("r1", null, () => {}, () => drops++);
  close();
  FakeSocket.last.onclose();
  assert.equal(drops, 1);
});
