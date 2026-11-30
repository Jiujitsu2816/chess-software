// Pure board helpers. No DOM, no network: this is the part of the frontend that can be tested alone.

export const FILES = "abcdefgh";

const PIECE_BY_SYMBOL = {
  k: "KING", q: "QUEEN", r: "ROOK", b: "BISHOP", n: "KNIGHT", p: "PAWN",
};

/**
 * Parses the FEN piece-placement field into rows from rank 8 (top) to rank 1 (bottom).
 * Each cell is null or { color: "WHITE" | "BLACK", type: "KING" | ... }.
 */
export function parsePlacement(placement) {
  const ranks = placement.split("/");
  if (ranks.length !== 8) throw new Error(`Invalid placement: ${placement}`);
  return ranks.map((rank) => {
    const row = [];
    for (const symbol of rank) {
      if (/[1-8]/.test(symbol)) {
        for (let i = 0; i < Number(symbol); i++) row.push(null);
      } else {
        const type = PIECE_BY_SYMBOL[symbol.toLowerCase()];
        if (!type) throw new Error(`Unknown piece: ${symbol}`);
        row.push({ color: symbol === symbol.toUpperCase() ? "WHITE" : "BLACK", type });
      }
    }
    if (row.length !== 8) throw new Error(`Rank must describe 8 squares: ${rank}`);
    return row;
  });
}

/** Algebraic name of a cell given its row (0 = rank 8) and column (0 = file a). */
export function squareName(row, column) {
  return `${FILES[column]}${8 - row}`;
}

/** Returns the piece color on a square name such as "e2", or null if the square is empty. */
export function pieceColorAt(rows, square) {
  const { row, column } = locate(square);
  const piece = rows[row][column];
  return piece ? piece.color : null;
}

export function locate(square) {
  if (!/^[a-h][1-8]$/.test(square)) throw new Error(`Invalid square: ${square}`);
  return { row: 8 - Number(square[1]), column: FILES.indexOf(square[0]) };
}
