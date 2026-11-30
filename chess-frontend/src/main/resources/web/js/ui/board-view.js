import { parsePlacement, squareName } from "../domain/board.js";

const SYMBOLS = {
  WHITE: { KING: "♔", QUEEN: "♕", ROOK: "♖", BISHOP: "♗", KNIGHT: "♘", PAWN: "♙" },
  BLACK: { KING: "♚", QUEEN: "♛", ROOK: "♜", BISHOP: "♝", KNIGHT: "♞", PAWN: "♟" },
};

/** Input/output adapter for the board: draws the position and reports clicks. */
export function renderBoard(container, placement, { selected = null, legalTargets = [], onSquareClick }) {
  const rows = parsePlacement(placement);
  const cells = [];
  rows.forEach((row, rowIndex) => {
    row.forEach((piece, column) => {
      const square = squareName(rowIndex, column);
      const classes = ["square", (rowIndex + column) % 2 === 0 ? "dark" : "light"];
      if (square === selected) classes.push("selected");
      if (legalTargets.includes(square)) classes.push("target");
      const label = piece ? `${piece.color.toLowerCase()} ${piece.type.toLowerCase()}` : "empty";
      cells.push(
        `<button type="button" class="${classes.join(" ")}" data-square="${square}" aria-label="${square}, ${label}">` +
        `<span class="piece">${piece ? SYMBOLS[piece.color][piece.type] : ""}</span>` +
        (column === 0 ? `<span class="rank">${8 - rowIndex}</span>` : "") +
        (rowIndex === 7 ? `<span class="file">${"abcdefgh"[column]}</span>` : "") +
        `</button>`);
    });
  });
  container.innerHTML = `<div class="board" role="grid">${cells.join("")}</div>`;
  container.querySelectorAll("button.square").forEach((button) => {
    button.addEventListener("click", () => onSquareClick(button.dataset.square));
  });
}
