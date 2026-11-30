import { test } from "node:test";
import assert from "node:assert/strict";
import { HttpGameService, GameServiceError } from "../../main/resources/web/js/adapter/http-game-service.js";

/** Fake fetch that records the request and answers with a canned status and body. */
function fakeFetch(status, body) {
  const requests = [];
  const fetchImpl = async (url, options) => {
    requests.push({ url, options });
    return { ok: status >= 200 && status < 300, status, json: async () => body };
  };
  return { requests, fetchImpl };
}

test("sends the token as a Bearer header and JSON bodies", async () => {
  const { requests, fetchImpl } = fakeFetch(200, { id: "r1" });
  const service = new HttpGameService("http://localhost:7070/", fetchImpl);
  await service.makeMove("tok", "r1", "e2", "e4");
  const [{ url, options }] = requests;
  assert.equal(url, "http://localhost:7070/api/rooms/r1/moves");
  assert.equal(options.method, "POST");
  assert.equal(options.headers.Authorization, "Bearer tok");
  assert.deepEqual(JSON.parse(options.body), { from: "e2", to: "e4" });
});

test("maps backend error bodies to GameServiceError with code and message", async () => {
  const { fetchImpl } = fakeFetch(422, { error: "illegal_move", message: "bishop cannot move" });
  const service = new HttpGameService("http://localhost:7070", fetchImpl);
  await assert.rejects(service.makeMove("tok", "r1", "c1", "c3"), (error) => {
    assert.ok(error instanceof GameServiceError);
    assert.equal(error.code, "illegal_move");
    assert.equal(error.status, 422);
    assert.equal(error.message, "bishop cannot move");
    return true;
  });
});

test("reports an unreachable backend in plain language", async () => {
  const service = new HttpGameService("http://localhost:1", async () => { throw new TypeError("fetch failed"); });
  await assert.rejects(service.listRooms(), /Cannot reach the backend/);
});

test("includes the promotion piece only when given", async () => {
  const { requests, fetchImpl } = fakeFetch(200, {});
  const service = new HttpGameService("http://localhost:7070", fetchImpl);
  await service.makeMove("tok", "r1", "b7", "a8", "KNIGHT");
  await service.makeMove("tok", "r1", "e2", "e4");
  assert.deepEqual(JSON.parse(requests[0].options.body), { from: "b7", to: "a8", promotion: "KNIGHT" });
  assert.deepEqual(JSON.parse(requests[1].options.body), { from: "e2", to: "e4" });
});

test("sends chat messages to the room messages route", async () => {
  const { requests, fetchImpl } = fakeFetch(201, { author: "Alice", text: "hi" });
  const service = new HttpGameService("http://localhost:7070", fetchImpl);
  await service.sendMessage("tok", "r1", "hi");
  assert.equal(requests[0].url, "http://localhost:7070/api/rooms/r1/messages");
  assert.deepEqual(JSON.parse(requests[0].options.body), { text: "hi" });
});
