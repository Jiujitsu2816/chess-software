import { test } from "node:test";
import assert from "node:assert/strict";
import { RoomEventsAdapter } from "../../main/resources/web/js/adapter/room-events.js";

class FakeSocket {
  static last = null;
  constructor(url) { this.url = url; this.closed = false; FakeSocket.last = this; }
  close() { this.closed = true; }
  emit(data) { this.onmessage({ data }); }
}

test("connects to /ws with the room id and parses JSON frames", () => {
  const adapter = new RoomEventsAdapter("http://localhost:7070", FakeSocket);
  const received = [];
  const close = adapter.connect("room 1", (event) => received.push(event));
  assert.equal(FakeSocket.last.url, "ws://localhost:7070/ws?roomId=room%201");
  FakeSocket.last.emit('{"type":"move_played","room":{"id":"room 1"}}');
  FakeSocket.last.emit("not json");
  assert.deepEqual(received, [{ type: "move_played", room: { id: "room 1" } }]);
  close();
  assert.equal(FakeSocket.last.closed, true);
});
