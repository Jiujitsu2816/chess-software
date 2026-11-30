// Pure board helpers: no DOM and no network, so they are easy to test.

const SIZE = 8;
const FILES = "abcdefgh";
const PIECE_BY_LETTER = { k: "KING", q: "QUEEN", r: "ROOK", b: "BISHOP", n: "KNIGHT", p: "PAWN" };

/**
 * Parses the FEN piece-placement field into 8 rows, from rank 8 (top) to rank 1 (bottom).
 * Each cell is null or { color: "WHITE" | "BLACK", type: "KING" | "QUEEN" | ... }.
 */
export function parsePlacement(placement) {
  const ranks = placement.split("/");
  if (ranks.length !== SIZE) throw new Error(`Invalid placement: ${placement}`);
  return ranks.map((rank) => {
    const row = [];
    for (const letter of rank) {
      if (/[1-8]/.test(letter)) {
        row.push(...Array(Number(letter)).fill(null));  // a digit counts empty squares
      } else {
        const type = PIECE_BY_LETTER[letter.toLowerCase()];
        if (!type) throw new Error(`Unknown piece: ${letter}`);
        row.push({ color: letter === letter.toUpperCase() ? "WHITE" : "BLACK", type });
      }
    }
    if (row.length !== SIZE) throw new Error(`Rank must describe 8 squares: ${rank}`);
    return row;
  });
}

/** Algebraic name of a cell, e.g. row 0 / column 0 is "a8" and row 7 / column 7 is "h1". */
export function squareName(row, column) {
  return `${FILES[column]}${SIZE - row}`;
}

/** Color of the piece on a square such as "e2", or null if the square is empty. */
export function pieceColorAt(rows, square) {
  if (!/^[a-h][1-8]$/.test(square)) throw new Error(`Invalid square: ${square}`);
  const piece = rows[SIZE - Number(square[1])][FILES.indexOf(square[0])];
  return piece ? piece.color : null;
}
