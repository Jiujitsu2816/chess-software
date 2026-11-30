package software.ulpgc.chess.core.model;

import software.ulpgc.chess.core.rules.IllegalMoveException;
import software.ulpgc.chess.core.rules.MoveRules;

import java.util.Objects;
import java.util.Optional;

/**
 * A chess game with the full move rules: piece patterns, castling, en passant, promotion,
 * and the ban on leaving the own king in check. After each move it detects checkmate and stalemate.
 *
 * <p>Not implemented: draws by the fifty-move rule, threefold repetition or insufficient material,
 * resignation and draw offers.
 */
public class ChessGame {
    public enum Status { ONGOING, CHECKMATE, STALEMATE }

    private final Board board;
    private Piece.Color activeColor;
    private CastlingRights castling;
    private Position enPassantTarget;
    private Status status;

    /** Starts from a board; castling rights are inferred from the kings and rooks on their home squares. */
    public ChessGame(Board board, Piece.Color activeColor) {
        this(board, activeColor, CastlingRights.inferFrom(board), null);
    }

    public ChessGame(Board board, Piece.Color activeColor, CastlingRights castling, Position enPassantTarget) {
        this.board = Objects.requireNonNull(board, "board");
        this.activeColor = Objects.requireNonNull(activeColor, "activeColor");
        this.castling = Objects.requireNonNull(castling, "castling");
        this.enPassantTarget = enPassantTarget;
        this.status = computeStatus();
    }

    public static ChessGame fromPosition(ChessPosition position) {
        return new ChessGame(position.board(), position.activeColor(),
                CastlingRights.fromFen(position.castlingRights()), position.enPassantTarget().orElse(null));
    }

    public Board getBoard() { return board; }
    public Piece.Color getActiveColor() { return activeColor; }
    public CastlingRights getCastlingRights() { return castling; }
    public Optional<Position> getEnPassantTarget() { return Optional.ofNullable(enPassantTarget); }
    public Status getStatus() { return status; }
    public boolean isOver() { return status != Status.ONGOING; }

    /** True when the side to move is in check (also true at checkmate). */
    public boolean isInCheck() { return MoveRules.isInCheck(board, activeColor); }

    /** The winner after checkmate; empty while the game goes on or after stalemate. */
    public Optional<Piece.Color> winner() {
        return status == Status.CHECKMATE ? Optional.of(activeColor.opposite()) : Optional.empty();
    }

    /** True when moving the piece on {@code from} to {@code to} is a promotion. */
    public boolean isPromotion(Position from, Position to) {
        Piece piece = board.getSquare(from).getPiece();
        return piece != null && piece.getType() == Piece.Type.PAWN && (to.row() == 0 || to.row() == 7);
    }

    public void move(Position from, Position to) {
        move(from, to, null);
    }

    /**
     * Plays a move. {@code promotion} chooses the new piece when a pawn reaches the last rank
     * (queen when null) and is ignored otherwise. The game is unchanged if the move is rejected.
     */
    public void move(Position from, Position to, Piece.Type promotion) {
        if (isOver()) throw new IllegalMoveException("The game is over");
        Piece piece = board.getSquare(from).getPiece();
        if (piece == null) throw new IllegalMoveException("No piece at " + from);
        if (piece.getColor() != activeColor) throw new IllegalMoveException("It is " + activeColor + "'s turn");
        if (promotion == Piece.Type.KING || promotion == Piece.Type.PAWN)
            throw new IllegalMoveException("A pawn can only promote to queen, rook, bishop or knight");
        MoveRules.validate(board, from, to, castling, enPassantTarget);

        Board trial = board.copy();
        apply(trial, from, to, promotion);
        if (MoveRules.isInCheck(trial, activeColor))
            throw new IllegalMoveException(MoveRules.isInCheck(board, activeColor)
                    ? "Your king is in check" : "That move would leave your king in check");

        apply(board, from, to, promotion);
        updateCastlingRights(piece, from, to);
        enPassantTarget = piece.getType() == Piece.Type.PAWN && Math.abs(to.row() - from.row()) == 2
                ? new Position((from.row() + to.row()) / 2, from.column()) : null;
        activeColor = activeColor.opposite();
        status = computeStatus();
    }

    private void apply(Board target, Position from, Position to, Piece.Type promotion) {
        Piece piece = target.getSquare(from).getPiece();
        if (MoveRules.isCastlingMove(piece, from, to)) {
            boolean kingSide = to.column() == 6;
            Position rookFrom = new Position(from.row(), kingSide ? 7 : 0);
            Position rookTo = new Position(from.row(), kingSide ? 5 : 3);
            target.movePiece(rookFrom, rookTo);
        }
        boolean enPassant = piece.getType() == Piece.Type.PAWN && from.column() != to.column()
                && target.getSquare(to).isEmpty();
        if (enPassant) target.replacePiece(new Position(from.row(), to.column()), null);
        target.movePiece(from, to);
        if (piece.getType() == Piece.Type.PAWN && (to.row() == 0 || to.row() == 7))
            target.replacePiece(to, new Piece(promotion == null ? Piece.Type.QUEEN : promotion, piece.getColor()));
    }

    private void updateCastlingRights(Piece piece, Position from, Position to) {
        if (piece.getType() == Piece.Type.KING) castling = castling.withoutKing(piece.getColor());
        castling = castling.withoutCorner(from).withoutCorner(to);
    }

    private Status computeStatus() {
        if (hasLegalMove()) return Status.ONGOING;
        return MoveRules.isInCheck(board, activeColor) ? Status.CHECKMATE : Status.STALEMATE;
    }

    private boolean hasLegalMove() {
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                Position from = new Position(row, column);
                Piece piece = board.getSquare(from).getPiece();
                if (piece == null || piece.getColor() != activeColor) continue;
                for (int toRow = 0; toRow < 8; toRow++)
                    for (int toColumn = 0; toColumn < 8; toColumn++)
                        if (isLegal(from, new Position(toRow, toColumn))) return true;
            }
        }
        return false;
    }

    private boolean isLegal(Position from, Position to) {
        try {
            MoveRules.validate(board, from, to, castling, enPassantTarget);
        } catch (IllegalMoveException exception) {
            return false;
        }
        Board trial = board.copy();
        apply(trial, from, to, null);
        return !MoveRules.isInCheck(trial, activeColor);
    }
}
