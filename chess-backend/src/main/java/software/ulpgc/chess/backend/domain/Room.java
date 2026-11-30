package software.ulpgc.chess.backend.domain;

import software.ulpgc.chess.core.model.Board;
import software.ulpgc.chess.core.model.ChessGame;
import software.ulpgc.chess.core.model.Piece;
import software.ulpgc.chess.core.model.Position;
import software.ulpgc.chess.core.rules.IllegalMoveException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static software.ulpgc.chess.backend.domain.BackendException.Code.*;

/**
 * A room holds one game between two players. The move list is the source of truth: the game is
 * rebuilt by replaying it when the room is loaded, so the history and the position cannot diverge.
 */
public class Room {
    public enum Result { WHITE_WINS, BLACK_WINS, DRAW }

    private final String id;
    private final String code;
    private final String whiteId;
    private String blackId;
    private final List<Move> moves;
    private final Instant createdAt;
    private final ChessGame game;

    private Room(String id, String code, String whiteId, String blackId, List<Move> moves, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = Objects.requireNonNull(code, "code");
        this.whiteId = Objects.requireNonNull(whiteId, "whiteId");
        this.blackId = blackId;
        this.moves = new ArrayList<>(moves);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.game = new ChessGame(Board.initialPosition(), Piece.Color.WHITE);
        for (Move move : moves) game.move(move.from(), move.to(), move.promotion());
    }

    public static Room create(String id, String code, String hostId, Instant now) {
        return new Room(id, code, hostId, null, List.of(), now);
    }

    /** Rebuilds a room from storage by replaying its moves through the rules. */
    public static Room restore(String id, String code, String whiteId, String blackId,
                               List<Move> moves, Instant createdAt) {
        return new Room(id, code, whiteId, blackId, moves, createdAt);
    }

    public void join(String userId) {
        if (blackId != null) throw new BackendException(ROOM_FULL, "The room already has two players");
        if (userId.equals(whiteId)) throw new BackendException(SAME_PLAYER, "You are already in this room");
        blackId = userId;
    }

    /**
     * Validates participant, turn and chess rules, then appends the move. {@code promotion} is used
     * only when a pawn reaches the last rank (queen if null). Throws BackendException on any violation.
     */
    public Move play(String userId, Position from, Position to, Piece.Type promotion, Instant now) {
        if (!userId.equals(whiteId) && !userId.equals(blackId))
            throw new BackendException(NOT_PARTICIPANT, "Only the players of this room can move");
        if (blackId == null)
            throw new BackendException(GAME_NOT_STARTED, "The game starts when a second player joins");
        if (game.isOver()) throw new BackendException(GAME_OVER, "The game is over");
        Piece.Color color = colorOf(userId);
        if (game.getActiveColor() != color) throw new BackendException(NOT_YOUR_TURN, "It is not your turn");

        Piece.Type appliedPromotion = game.isPromotion(from, to)
                ? (promotion == null ? Piece.Type.QUEEN : promotion) : null;
        try {
            game.move(from, to, appliedPromotion);
        } catch (IllegalMoveException exception) {
            throw new BackendException(ILLEGAL_MOVE, exception.getMessage());
        }
        Move move = new Move(moves.size() + 1, color, from, to, appliedPromotion, now);
        moves.add(move);
        return move;
    }

    public GameStatus status() {
        if (blackId == null) return GameStatus.WAITING_FOR_OPPONENT;
        return game.isOver() ? GameStatus.FINISHED : GameStatus.IN_PROGRESS;
    }

    public Optional<Result> result() {
        return switch (game.getStatus()) {
            case ONGOING -> Optional.empty();
            case STALEMATE -> Optional.of(Result.DRAW);
            case CHECKMATE -> Optional.of(game.winner().orElseThrow() == Piece.Color.WHITE
                    ? Result.WHITE_WINS : Result.BLACK_WINS);
        };
    }

    /** CHECKMATE or STALEMATE once the game is over. */
    public Optional<ChessGame.Status> endReason() {
        return game.isOver() ? Optional.of(game.getStatus()) : Optional.empty();
    }

    public boolean inCheck() {
        return game.isInCheck();
    }

    public Piece.Color activeColor() {
        return game.getActiveColor();
    }

    /** A copy of the current position, so callers cannot change the game. */
    public Board board() {
        return game.getBoard().copy();
    }

    public Piece.Color colorOf(String userId) {
        if (userId.equals(whiteId)) return Piece.Color.WHITE;
        if (userId.equals(blackId)) return Piece.Color.BLACK;
        throw new BackendException(NOT_PARTICIPANT, "User is not a player of this room");
    }

    public String id() { return id; }
    public String code() { return code; }
    public String whiteId() { return whiteId; }
    public String blackId() { return blackId; }
    public List<Move> moves() { return List.copyOf(moves); }
    public Instant createdAt() { return createdAt; }
}
