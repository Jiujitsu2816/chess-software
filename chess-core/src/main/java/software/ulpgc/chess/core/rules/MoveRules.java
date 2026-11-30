package software.ulpgc.chess.core.rules;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.CastlingRights;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;

/**
 * Piece movement and attack rules.
 *
 * <p>{@link #validate} checks the movement pattern of a piece, including castling and en passant,
 * given the castling rights and en passant target of the position. Whether the move leaves the
 * own king in check is checked by ChessGame, which tries the move on a copy of the board.
 */
public final class MoveRules {
    private MoveRules() {}

    /** Pattern check without castling or en passant (no game context). */
    public static void validate(Board board, Position from, Position to) {
        validate(board, from, to, CastlingRights.NONE, null);
    }

    public static void validate(Board board, Position from, Position to,
                                CastlingRights castling, Position enPassantTarget) {
        if (from.equals(to)) throw new IllegalMoveException("Choose a different destination");
        Piece piece = board.getSquare(from).getPiece();
        if (piece == null) throw new IllegalMoveException("No piece at " + from);
        Piece target = board.getSquare(to).getPiece();
        if (target != null && target.getColor() == piece.getColor())
            throw new IllegalMoveException("Cannot capture your own piece");

        boolean legal = switch (piece.getType()) {
            case PAWN -> isPawnMove(board, piece, from, to, target, enPassantTarget);
            case KING -> isKingStep(from, to) || isCastling(board, piece, from, to, castling);
            default -> attacks(board, from, to);
        };
        if (!legal) throw new IllegalMoveException(name(piece) + " cannot move from " + from + " to " + to);
    }

    /** True when the king's move from {@code from} to {@code to} is a castling (two files sideways). */
    public static boolean isCastlingMove(Piece piece, Position from, Position to) {
        return piece.getType() == Piece.Type.KING && from.row() == to.row()
                && Math.abs(to.column() - from.column()) == 2;
    }

    /** True when the piece on {@code from} attacks {@code target}, ignoring whose turn it is. */
    public static boolean attacks(Board board, Position from, Position target) {
        Piece piece = board.getSquare(from).getPiece();
        if (piece == null || from.equals(target)) return false;
        int dRow = target.row() - from.row();
        int dColumn = target.column() - from.column();
        int absRow = Math.abs(dRow);
        int absColumn = Math.abs(dColumn);
        return switch (piece.getType()) {
            case PAWN -> dRow == direction(piece.getColor()) && absColumn == 1;
            case KNIGHT -> (absRow == 1 && absColumn == 2) || (absRow == 2 && absColumn == 1);
            case BISHOP -> absRow == absColumn && pathClear(board, from, target);
            case ROOK -> (dRow == 0 || dColumn == 0) && pathClear(board, from, target);
            case QUEEN -> (absRow == absColumn || dRow == 0 || dColumn == 0) && pathClear(board, from, target);
            case KING -> Math.max(absRow, absColumn) == 1;
        };
    }

    public static boolean isSquareAttacked(Board board, Position square, Piece.Color by) {
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                Position from = new Position(row, column);
                Piece piece = board.getSquare(from).getPiece();
                if (piece != null && piece.getColor() == by && attacks(board, from, square)) return true;
            }
        }
        return false;
    }

    public static boolean isInCheck(Board board, Piece.Color color) {
        Position king = findKing(board, color);
        return king != null && isSquareAttacked(board, king, color.opposite());
    }

    public static Position findKing(Board board, Piece.Color color) {
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                Position position = new Position(row, column);
                Piece piece = board.getSquare(position).getPiece();
                if (piece != null && piece.getType() == Piece.Type.KING && piece.getColor() == color) return position;
            }
        }
        return null;
    }

    private static boolean isPawnMove(Board board, Piece pawn, Position from, Position to,
                                      Piece target, Position enPassantTarget) {
        int direction = direction(pawn.getColor());
        int dRow = to.row() - from.row();
        int dColumn = to.column() - from.column();
        if (dColumn == 0) {
            if (target != null) return false;
            if (dRow == direction) return true;
            int startRow = pawn.getColor() == Piece.Color.WHITE ? 1 : 6;
            return dRow == 2 * direction && from.row() == startRow
                    && board.getSquare(new Position(from.row() + direction, from.column())).isEmpty();
        }
        if (Math.abs(dColumn) != 1 || dRow != direction) return false;
        return target != null || to.equals(enPassantTarget);
    }

    private static boolean isKingStep(Position from, Position to) {
        return Math.max(Math.abs(to.row() - from.row()), Math.abs(to.column() - from.column())) == 1;
    }

    /**
     * Castling: king on its starting square, right still available, rook in its corner,
     * empty squares between them, and the king is not in check and does not pass through
     * or land on an attacked square.
     */
    private static boolean isCastling(Board board, Piece king, Position from, Position to, CastlingRights castling) {
        if (!isCastlingMove(king, from, to)) return false;
        Piece.Color color = king.getColor();
        int homeRow = color == Piece.Color.WHITE ? 0 : 7;
        if (from.row() != homeRow || from.column() != 4) return false;
        boolean kingSide = to.column() == 6;
        if (kingSide ? !castling.kingSide(color) : !castling.queenSide(color)) return false;

        Piece rook = board.getSquare(new Position(homeRow, kingSide ? 7 : 0)).getPiece();
        if (rook == null || rook.getType() != Piece.Type.ROOK || rook.getColor() != color) return false;
        int[] mustBeEmpty = kingSide ? new int[]{5, 6} : new int[]{1, 2, 3};
        for (int column : mustBeEmpty)
            if (!board.getSquare(new Position(homeRow, column)).isEmpty()) return false;

        Piece.Color enemy = color.opposite();
        int step = kingSide ? 1 : -1;
        for (int column = 4; column != 4 + 3 * step; column += step)
            if (isSquareAttacked(board, new Position(homeRow, column), enemy)) return false;
        return true;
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

    private static int direction(Piece.Color color) {
        return color == Piece.Color.WHITE ? 1 : -1;
    }

    private static String name(Piece piece) {
        return piece.getType().name().toLowerCase();
    }
}
