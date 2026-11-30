package software.ulpgc.chess.core.model;

import java.util.Objects;

/** The 64 squares and the pieces on them. It moves pieces but knows nothing about chess rules. */
public class Board {
    private final Square[][] squares = new Square[Position.SIZE][Position.SIZE];

    /** Creates an empty board. */
    public Board() {
        for (Position position : Position.all())
            squares[position.row()][position.column()] = new Square(position);
    }

    /** The standard starting position. */
    public static Board initialPosition() {
        Board board = new Board();
        Piece.Type[] backRank = {Piece.Type.ROOK, Piece.Type.KNIGHT, Piece.Type.BISHOP,
                Piece.Type.QUEEN, Piece.Type.KING, Piece.Type.BISHOP, Piece.Type.KNIGHT, Piece.Type.ROOK};
        for (int column = 0; column < 8; column++) {
            board.placePiece(new Position(0, column), new Piece(backRank[column], Piece.Color.WHITE));
            board.placePiece(new Position(1, column), new Piece(Piece.Type.PAWN, Piece.Color.WHITE));
            board.placePiece(new Position(6, column), new Piece(Piece.Type.PAWN, Piece.Color.BLACK));
            board.placePiece(new Position(7, column), new Piece(backRank[column], Piece.Color.BLACK));
        }
        return board;
    }

    /** Independent copy, used to try a move without touching the real board. Pieces are immutable. */
    public Board copy() {
        Board copy = new Board();
        for (Position position : Position.all())
            copy.getSquare(position).setPiece(getSquare(position).getPiece());
        return copy;
    }

    /** Puts a piece on a square, replacing whatever was there (used for promotion and castling). */
    void replacePiece(Position position, Piece piece) {
        getSquare(position).setPiece(piece);
    }

    public Square getSquare(Position position) {
        Objects.requireNonNull(position, "position");
        return squares[position.row()][position.column()];
    }

    public void placePiece(Position position, Piece piece) {
        Objects.requireNonNull(piece, "piece");
        Square square = getSquare(position);
        if (!square.isEmpty()) throw new IllegalArgumentException("Square is occupied: " + position);
        square.setPiece(piece);
    }

    /** Moves a piece, capturing whatever is on the destination. The rules are checked by ChessGame. */
    public void movePiece(Position from, Position to) {
        Square source = getSquare(from);
        Square destination = getSquare(to);
        if (from.equals(to)) throw new IllegalArgumentException("Choose a different destination");
        if (source.isEmpty()) throw new IllegalArgumentException("No piece at " + from);
        if (!destination.isEmpty() && destination.getPiece().getColor() == source.getPiece().getColor())
            throw new IllegalArgumentException("Cannot capture your own piece");
        destination.setPiece(source.getPiece());
        source.setPiece(null);
    }

    /** Text drawing of the board, rank 8 at the top; useful for tests and debugging. */
    @Override
    public String toString() {
        StringBuilder result = new StringBuilder();
        for (int row = 7; row >= 0; row--) {
            result.append(row + 1).append(" ");
            for (int column = 0; column < 8; column++) {
                Square square = squares[row][column];
                result.append(square.isEmpty() ? "." : square.getPiece()).append(" ");
            }
            result.append('\n');
        }
        return result.append("  a b c d e f g h\n").toString();
    }
}
