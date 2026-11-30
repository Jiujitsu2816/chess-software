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
}
