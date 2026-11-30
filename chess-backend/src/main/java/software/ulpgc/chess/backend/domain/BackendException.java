package software.ulpgc.chess.backend.domain;

/** Any refused request. The stable {@code code} lets the web adapter choose the HTTP status. */
public class BackendException extends RuntimeException {
    public enum Code {
        INVALID_REQUEST, UNAUTHORIZED, ROOM_NOT_FOUND, ROOM_FULL, SAME_PLAYER,
        NOT_PARTICIPANT, GAME_NOT_STARTED, GAME_OVER, NOT_YOUR_TURN, ILLEGAL_MOVE
    }

    private final Code code;

    public BackendException(Code code, String message) {
        super(message);
        this.code = code;
    }

    public Code code() {
        return code;
    }
}
