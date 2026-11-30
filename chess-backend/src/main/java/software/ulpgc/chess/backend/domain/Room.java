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

import static software.ulpgc.chess.backend.domain.BackendException.Code.*;

/**
 * A room holds one game between two players. The move list is the source of truth:
 * the board is rebuilt by replaying it, so the history and the position cannot diverge.
 */
public class Room {
    private final String id;
    private final String code;
    private final String whiteId;
    private String blackId;
    private final List<Move> moves;
    private final Instant createdAt;

    private Room(String id, String code, String whiteId, String blackId, List<Move> moves, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = Objects.requireNonNull(code, "code");
        this.whiteId = Objects.requireNonNull(whiteId, "whiteId");
        this.blackId = blackId;
        this.moves = new ArrayList<>(moves);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public static Room create(String id, String code, String hostId, Instant now) {
        return new Room(id, code, hostId, null, List.of(), now);
    }

    /** Rebuilds a room from storage. The moves were validated when they were first played. */
    public static Room restore(String id, String code, String whiteId, String blackId,
                               List<Move> moves, Instant createdAt) {
        return new Room(id, code, whiteId, blackId, moves, createdAt);
    }

    public void join(String userId) {
        if (blackId != null) throw new BackendException(ROOM_FULL, "The room already has two players");
        if (userId.equals(whiteId)) throw new BackendException(SAME_PLAYER, "You are already in this room");
        blackId = userId;
    }

    /** Validates turn and rules, then appends the move. Throws BackendException on any violation. */
    public Move play(String userId, Position from, Position to, Instant now) {
        if (!userId.equals(whiteId) && !userId.equals(blackId))
            throw new BackendException(NOT_PARTICIPANT, "Only the players of this room can move");
        if (status() != GameStatus.IN_PROGRESS)
            throw new BackendException(GAME_NOT_STARTED, "The game starts when a second player joins");
        Piece.Color color = colorOf(userId);
        ChessGame game = replay();
        if (game.getActiveColor() != color) throw new BackendException(NOT_YOUR_TURN, "It is not your turn");
        try {
            game.move(from, to);
        } catch (IllegalMoveException exception) {
            throw new BackendException(ILLEGAL_MOVE, exception.getMessage());
        }
        Move move = new Move(moves.size() + 1, color, from, to, now);
        moves.add(move);
        return move;
    }

    public GameStatus status() {
        return blackId == null ? GameStatus.WAITING_FOR_OPPONENT : GameStatus.IN_PROGRESS;
    }

    public Piece.Color activeColor() {
        return replay().getActiveColor();
    }

    public Board board() {
        return replay().getBoard();
    }

    public Piece.Color colorOf(String userId) {
        if (userId.equals(whiteId)) return Piece.Color.WHITE;
        if (userId.equals(blackId)) return Piece.Color.BLACK;
        throw new BackendException(NOT_PARTICIPANT, "User is not a player of this room");
    }

    private ChessGame replay() {
        ChessGame game = new ChessGame(Board.initialPosition(), Piece.Color.WHITE);
        for (Move move : moves) game.move(move.from(), move.to());
        return game;
    }

    public String id() { return id; }
    public String code() { return code; }
    public String whiteId() { return whiteId; }
    public String blackId() { return blackId; }
    public List<Move> moves() { return List.copyOf(moves); }
    public Instant createdAt() { return createdAt; }
}
