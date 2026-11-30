package software.ulpgc.chess.core.rules;

/** Thrown when a move breaks the implemented movement rules. */
public class IllegalMoveException extends IllegalArgumentException {
    public IllegalMoveException(String message) {
        super(message);
    }
}
