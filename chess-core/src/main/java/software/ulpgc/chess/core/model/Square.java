package software.ulpgc.chess.core.model;

import java.util.Objects;

/** One square of the board: a fixed position and, optionally, a piece. */
public class Square {
    private final Position position;
    private Piece piece;

    public Square(Position position) {
        this.position = Objects.requireNonNull(position, "position");
    }

    public Position getPosition() { return position; }
    /** Returns null when the square is empty. */
    public Piece getPiece() { return piece; }
    public boolean isEmpty() { return piece == null; }
    void setPiece(Piece piece) { this.piece = piece; }
}
