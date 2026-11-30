package software.ulpgc.chess.core.model;

/** Which castlings are still allowed. Lost when the king or the corresponding rook moves or is captured. */
public record CastlingRights(boolean whiteKingSide, boolean whiteQueenSide,
                             boolean blackKingSide, boolean blackQueenSide) {

    public static final CastlingRights NONE = new CastlingRights(false, false, false, false);
    public static final CastlingRights ALL = new CastlingRights(true, true, true, true);

    /** Parses the FEN castling field: "-" or any of K, Q, k, q. */
    public static CastlingRights fromFen(String field) {
        if (field == null || field.equals("-")) return NONE;
        return new CastlingRights(field.contains("K"), field.contains("Q"), field.contains("k"), field.contains("q"));
    }

    /** Assumes a right exists when the king and that rook are still on their starting squares. */
    public static CastlingRights inferFrom(Board board) {
        boolean whiteKing = is(board, "e1", Piece.Type.KING, Piece.Color.WHITE);
        boolean blackKing = is(board, "e8", Piece.Type.KING, Piece.Color.BLACK);
        return new CastlingRights(
                whiteKing && is(board, "h1", Piece.Type.ROOK, Piece.Color.WHITE),
                whiteKing && is(board, "a1", Piece.Type.ROOK, Piece.Color.WHITE),
                blackKing && is(board, "h8", Piece.Type.ROOK, Piece.Color.BLACK),
                blackKing && is(board, "a8", Piece.Type.ROOK, Piece.Color.BLACK));
    }

    public boolean kingSide(Piece.Color color) {
        return color == Piece.Color.WHITE ? whiteKingSide : blackKingSide;
    }

    public boolean queenSide(Piece.Color color) {
        return color == Piece.Color.WHITE ? whiteQueenSide : blackQueenSide;
    }

    public CastlingRights withoutKing(Piece.Color color) {
        return color == Piece.Color.WHITE
                ? new CastlingRights(false, false, blackKingSide, blackQueenSide)
                : new CastlingRights(whiteKingSide, whiteQueenSide, false, false);
    }

    /** Removes the right tied to a rook corner when a piece leaves or arrives at it. */
    public CastlingRights withoutCorner(Position square) {
        return switch (square.toString()) {
            case "h1" -> new CastlingRights(false, whiteQueenSide, blackKingSide, blackQueenSide);
            case "a1" -> new CastlingRights(whiteKingSide, false, blackKingSide, blackQueenSide);
            case "h8" -> new CastlingRights(whiteKingSide, whiteQueenSide, false, blackQueenSide);
            case "a8" -> new CastlingRights(whiteKingSide, whiteQueenSide, blackKingSide, false);
            default -> this;
        };
    }

    public String toFen() {
        String fen = (whiteKingSide ? "K" : "") + (whiteQueenSide ? "Q" : "")
                + (blackKingSide ? "k" : "") + (blackQueenSide ? "q" : "");
        return fen.isEmpty() ? "-" : fen;
    }

    private static boolean is(Board board, String square, Piece.Type type, Piece.Color color) {
        Piece piece = board.getSquare(Position.fromNotation(square)).getPiece();
        return piece != null && piece.getType() == type && piece.getColor() == color;
    }
}
