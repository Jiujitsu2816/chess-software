package software.ulpgc.chess.backend.domain;

/** Business error with a stable code that the web adapter maps to an HTTP status. */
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
