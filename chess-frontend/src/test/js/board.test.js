import { test } from "node:test";
import assert from "node:assert/strict";
import { parsePlacement, squareName, pieceColorAt } from "../../main/resources/web/js/domain/board.js";

const START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR";

test("parses the starting position with rank 8 on top", () => {
  const rows = parsePlacement(START);
  assert.equal(rows[0][0].type, "ROOK");
  assert.equal(rows[0][0].color, "BLACK");
  assert.equal(rows[7][4].type, "KING");
  assert.equal(rows[7][4].color, "WHITE");
  assert.equal(rows[4][4], null);
});

test("maps rows and columns to algebraic squares", () => {
  assert.equal(squareName(0, 0), "a8");
  assert.equal(squareName(7, 7), "h1");
  assert.equal(pieceColorAt(parsePlacement(START), "e2"), "WHITE");
  assert.equal(pieceColorAt(parsePlacement(START), "e4"), null);
});

test("rejects malformed placements", () => {
  assert.throws(() => parsePlacement("8/8/8"));
  assert.throws(() => parsePlacement("9/8/8/8/8/8/8/8"));
  assert.throws(() => parsePlacement("7X/8/8/8/8/8/8/8"));
});
