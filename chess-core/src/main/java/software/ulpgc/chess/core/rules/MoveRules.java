package software.ulpgc.chess.core.rules;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;

/**
 * Movement patterns for each piece, with blocked-path and friendly-capture checks.
 *
 * <p>Implemented: piece patterns, blocked paths, captures, pawn double step from the
 * starting rank, pawn diagonal captures.
 * <p>Not implemented (explicit limits): check and checkmate detection (a move that leaves
 * the own king in check is accepted), castling, en passant, promotion (a pawn reaching the
 * last rank stays a pawn), draw rules.
 */
public final class MoveRules {
    private MoveRules() {}

    /** Throws IllegalMoveException if moving the piece on {@code from} to {@code to} breaks the rules. */
    public static void validate(Board board, Position from, Position to) {
        if (from.equals(to)) throw new IllegalMoveException("Choose a different destination");
        Piece piece = board.getSquare(from).getPiece();
        if (piece == null) throw new IllegalMoveException("No piece at " + from);
        Piece target = board.getSquare(to).getPiece();
        if (target != null && target.getColor() == piece.getColor())
            throw new IllegalMoveException("Cannot capture your own piece");

        int dRow = to.row() - from.row();
        int dColumn = to.column() - from.column();
        int absRow = Math.abs(dRow);
        int absColumn = Math.abs(dColumn);
        boolean legal = switch (piece.getType()) {
            case PAWN -> isPawnMove(board, piece, from, to, dRow, dColumn, target);
            case KNIGHT -> (absRow == 1 && absColumn == 2) || (absRow == 2 && absColumn == 1);
            case BISHOP -> absRow == absColumn && pathClear(board, from, to);
            case ROOK -> (dRow == 0 || dColumn == 0) && pathClear(board, from, to);
            case QUEEN -> (absRow == absColumn || dRow == 0 || dColumn == 0) && pathClear(board, from, to);
            case KING -> Math.max(absRow, absColumn) == 1;
        };
        if (!legal) throw new IllegalMoveException(piece.getType().name().toLowerCase() + " cannot move from " + from + " to " + to);
    }

    private static boolean isPawnMove(Board board, Piece pawn, Position from, Position to,
                                      int dRow, int dColumn, Piece target) {
        int direction = pawn.getColor() == Piece.Color.WHITE ? 1 : -1;
        int startRow = pawn.getColor() == Piece.Color.WHITE ? 1 : 6;
        if (dColumn == 0) {
            if (target != null) return false;
            if (dRow == direction) return true;
            if (dRow == 2 * direction && from.row() == startRow) {
                Position middle = new Position(from.row() + direction, from.column());
                return board.getSquare(middle).isEmpty();
            }
            return false;
        }
        return Math.abs(dColumn) == 1 && dRow == direction && target != null;
    }

    private static boolean pathClear(Board board, Position from, Position to) {
        int stepRow = Integer.signum(to.row() - from.row());
        int stepColumn = Integer.signum(to.column() - from.column());
        int row = from.row() + stepRow;
        int column = from.column() + stepColumn;
        while (row != to.row() || column != to.column()) {
            if (!board.getSquare(new Position(row, column)).isEmpty()) return false;
            row += stepRow;
            column += stepColumn;
        }
        return true;
    }
}
