package software.ulpgc.chess.core.model;

import java.util.Locale;
import java.util.Objects;

/** An immutable chess piece: its type and its color. */
public class Piece {
    public enum Type { KING, QUEEN, ROOK, BISHOP, KNIGHT, PAWN }

    public enum Color {
        WHITE, BLACK;

        public Color opposite() { return this == WHITE ? BLACK : WHITE; }
    }

    private final Type type;
    private final Color color;

    public Piece(Type type, Color color) {
        this.type = Objects.requireNonNull(type, "type");
        this.color = Objects.requireNonNull(color, "color");
    }

    public Type getType() { return type; }
    public Color getColor() { return color; }

    /** FEN letter: uppercase for white, lowercase for black, N for the knight. */
    @Override
    public String toString() {
        String symbol = type == Type.KNIGHT ? "N" : type.name().substring(0, 1);
        return color == Color.WHITE ? symbol : symbol.toLowerCase(Locale.ROOT);
    }
}
