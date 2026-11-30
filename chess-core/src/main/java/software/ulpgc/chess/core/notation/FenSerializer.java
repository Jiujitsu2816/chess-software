package software.ulpgc.chess.core.notation;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Square;

/** Writes the piece-placement field of FEN, the part a client needs to draw the board. */
public final class FenSerializer {
    private FenSerializer() {}

    public static String placement(Board board) {
        StringBuilder result = new StringBuilder();
        for (int rank = 7; rank >= 0; rank--) {
            int empty = 0;
            for (int column = 0; column < 8; column++) {
                Square square = board.getSquare(new software.ulpgc.chess.core.model.Position(rank, column));
                Piece piece = square.getPiece();
                if (piece == null) {
                    empty++;
                    continue;
                }
                if (empty > 0) result.append(empty);
                empty = 0;
                result.append(piece);
            }
            if (empty > 0) result.append(empty);
            if (rank > 0) result.append('/');
        }
        return result.toString();
    }
}
