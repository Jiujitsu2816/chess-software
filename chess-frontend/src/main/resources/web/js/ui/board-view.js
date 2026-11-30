import { parsePlacement, squareName } from "../domain/board.js";

const SYMBOLS = {
  WHITE: { KING: "♔", QUEEN: "♕", ROOK: "♖", BISHOP: "♗", KNIGHT: "♘", PAWN: "♙" },
  BLACK: { KING: "♚", QUEEN: "♛", ROOK: "♜", BISHOP: "♝", KNIGHT: "♞", PAWN: "♟" },
};

/**
 * Draws the board and reports clicks. {@code flipped} shows it from Black's side;
 * {@code highlighted} marks squares such as the last move.
 */
export function renderBoard(container, placement, { selected, highlighted = [], flipped = false, onSquareClick }) {
  const rows = parsePlacement(placement);
  const order = flipped ? [7, 6, 5, 4, 3, 2, 1, 0] : [0, 1, 2, 3, 4, 5, 6, 7];
  const cells = [];
  order.forEach((row, displayRow) => {
    order.forEach((_, displayColumn) => {
      const column = flipped ? 7 - displayColumn : displayColumn;
      const piece = rows[row][column];
      const square = squareName(row, column);
      const classes = ["square", (row + column) % 2 === 0 ? "light" : "dark"];
      if (square === selected) classes.push("selected");
      if (highlighted.includes(square)) classes.push("highlighted");
      const label = piece ? `${piece.color.toLowerCase()} ${piece.type.toLowerCase()}` : "empty";
      cells.push(
        `<button type="button" class="${classes.join(" ")}" data-square="${square}" aria-label="${square}, ${label}">` +
        `<span class="piece">${piece ? SYMBOLS[piece.color][piece.type] : ""}</span>` +
        (displayColumn === 0 ? `<span class="rank">${square[1]}</span>` : "") +
        (displayRow === 7 ? `<span class="file">${square[0]}</span>` : "") +
        `</button>`);
    });
  });
  container.innerHTML = `<div class="board">${cells.join("")}</div>`;
  container.querySelectorAll("button.square").forEach((button) =>
    button.addEventListener("click", () => onSquareClick(button.dataset.square)));
}
