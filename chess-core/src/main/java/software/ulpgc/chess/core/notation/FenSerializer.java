package software.ulpgc.chess.core.notation;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;

/** Writes the piece-placement field of FEN, the part a client needs to draw the board. */
public final class FenSerializer {
    private FenSerializer() {}

    public static String placement(Board board) {
        StringBuilder result = new StringBuilder();
        for (int row = Position.SIZE - 1; row >= 0; row--) {  // FEN starts at rank 8
            int emptySquares = 0;
            for (int column = 0; column < Position.SIZE; column++) {
                Piece piece = board.getSquare(new Position(row, column)).getPiece();
                if (piece == null) {
                    emptySquares++;
                    continue;
                }
                if (emptySquares > 0) result.append(emptySquares);
                emptySquares = 0;
                result.append(piece);
            }
            if (emptySquares > 0) result.append(emptySquares);
            if (row > 0) result.append('/');
        }
        return result.toString();
    }
}
