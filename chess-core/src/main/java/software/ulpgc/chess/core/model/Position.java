package software.ulpgc.chess.core.model;

import java.util.List;
import java.util.stream.IntStream;

/** A square of the board as zero-based coordinates: (0, 0) is a1, (7, 7) is h8. Row = rank - 1. */
public record Position(int row, int column) {
    public static final int SIZE = 8;
    private static final List<Position> ALL = IntStream.range(0, SIZE * SIZE)
            .mapToObj(index -> new Position(index / SIZE, index % SIZE)).toList();

    public Position {
        if (row < 0 || row >= SIZE || column < 0 || column >= SIZE)
            throw new IllegalArgumentException("Coordinates must be between 0 and 7");
    }

    /** The 64 squares, from a1 to h8. */
    public static List<Position> all() {
        return ALL;
    }

    public static Position fromNotation(String notation) {
        if (notation == null || !notation.matches("[a-h][1-8]"))
            throw new IllegalArgumentException("Use a square such as e4");
        return new Position(notation.charAt(1) - '1', notation.charAt(0) - 'a');
    }

    @Override
    public String toString() { return "" + (char) ('a' + column) + (row + 1); }
}
