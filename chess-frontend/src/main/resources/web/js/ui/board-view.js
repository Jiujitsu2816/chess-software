import { parsePlacement, squareName } from "../domain/board.js";

const SYMBOLS = {
  WHITE: { KING: "♔", QUEEN: "♕", ROOK: "♖", BISHOP: "♗", KNIGHT: "♘", PAWN: "♙" },
  BLACK: { KING: "♚", QUEEN: "♛", ROOK: "♜", BISHOP: "♝", KNIGHT: "♞", PAWN: "♟" },
};
const INDEXES = [0, 1, 2, 3, 4, 5, 6, 7];

/**
 * Draws the board inside `container` and calls `onSquareClick("e2")` when a square is clicked.
 * `flipped` shows the board from Black's side; `highlighted` marks squares such as the last move.
 */
export function renderBoard(container, placement, { selected, highlighted = [], flipped = false, onSquareClick }) {
  const rows = parsePlacement(placement);
  const order = flipped ? [...INDEXES].reverse() : INDEXES;  // flipping reverses rows and columns
  const cells = [];
  for (const row of order) {
    for (const column of order) {
      const square = squareName(row, column);
      const piece = rows[row][column];
      const classes = ["square", (row + column) % 2 === 0 ? "light" : "dark"];
      if (square === selected) classes.push("selected");
      if (highlighted.includes(square)) classes.push("highlighted");
      const label = piece ? `${piece.color.toLowerCase()} ${piece.type.toLowerCase()}` : "empty";
      const rankLabel = column === order[0] ? `<span class="rank">${square[1]}</span>` : "";
      const fileLabel = row === order[7] ? `<span class="file">${square[0]}</span>` : "";
      cells.push(
        `<button type="button" class="${classes.join(" ")}" data-square="${square}" aria-label="${square}, ${label}">` +
        `<span class="piece">${piece ? SYMBOLS[piece.color][piece.type] : ""}</span>${rankLabel}${fileLabel}</button>`);
    }
  }
  container.innerHTML = `<div class="board">${cells.join("")}</div>`;
  container.querySelectorAll("button.square").forEach((button) =>
    button.addEventListener("click", () => onSquareClick(button.dataset.square)));
}
